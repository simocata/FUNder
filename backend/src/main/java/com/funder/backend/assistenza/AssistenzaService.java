package com.funder.backend.assistenza;

import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.email.EmailDaInviare;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssistenzaService {

    static final Set<String> MOTIVI = Set.of("Informazioni sbagliate", "Evento che non esiste", "Contenuto offensivo",
            "Truffa o spam", "Altro");

    private final JdbcClient db;
    private final ApplicationEventPublisher eventi;

    public record Riepilogo(long utenti, long eventiInProgramma, long visite, long cuori, long segnalazioniAperte,
                            long messaggiDaLeggere) {
    }

    public record SegnalazioneAdmin(long id, long eventoId, String titolo, boolean visibile, String motivo,
                                    String dettagli, String chi, Instant creataIl) {
    }

    public record MessaggioAdmin(long id, String email, String oggetto, String testo, Instant creatoIl,
                                 String risposta, Instant rispostoIl) {
    }

    @Transactional
    public void scrivi(AssistenzaController.Messaggio messaggio) {
        db.sql("insert into messaggio_assistenza (email, oggetto, testo) values (?, ?, ?)")
                // nell'oggetto niente a capo: finirebbe nelle intestazioni dell'email di risposta
                .params(messaggio.email().strip(), messaggio.oggetto().replaceAll("\\s+", " ").strip(),
                        messaggio.testo().strip())
                .update();
    }

    /** Si segnalano solo gli eventi che si vedono. Segnalare due volte lo stesso evento non crea doppioni. */
    @Transactional
    public void segnala(long eventoId, long accountId, AssistenzaController.Segnalazione segnalazione) {
        if (!MOTIVI.contains(segnalazione.motivo())) {
            throw ErroreApplicazione.datiNonValidi("MOTIVO_NON_VALIDO", "Scegli il motivo", "motivo");
        }
        boolean siVede = db.sql("""
                        select count(*) from evento e join account a on a.id = e.organizzatore_id
                        where e.id = ? and e.visibile and not a.sospeso""")
                .param(eventoId).query(Long.class).single() > 0;
        if (!siVede) {
            throw ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
        }
        String dettagli = segnalazione.dettagli() == null || segnalazione.dettagli().isBlank()
                ? null : segnalazione.dettagli().strip();
        db.sql("insert into segnalazione (evento_id, account_id, motivo, dettagli) values (?, ?, ?, ?) on conflict do nothing")
                .params(eventoId, accountId, segnalazione.motivo(), dettagli)
                .update();
    }

    @Transactional(readOnly = true)
    public Riepilogo riepilogo() {
        return db.sql("""
                        select (select count(*) from account),
                               (select count(*) from evento where coalesce(fine, inizio) >= now()),
                               (select coalesce(sum(visite), 0) from evento),
                               (select count(*) from preferito),
                               (select count(*) from segnalazione where risolta_il is null),
                               (select count(*) from messaggio_assistenza where risposto_il is null)""")
                .query((r, n) -> new Riepilogo(r.getLong(1), r.getLong(2), r.getLong(3), r.getLong(4), r.getLong(5),
                        r.getLong(6)))
                .single();
    }

    @Transactional(readOnly = true)
    public List<SegnalazioneAdmin> segnalazioniAperte() {
        return db.sql("""
                        select s.id, e.id, e.titolo, e.visibile, s.motivo, s.dettagli, a.username, s.creata_il
                        from segnalazione s join evento e on e.id = s.evento_id
                        left join account a on a.id = s.account_id
                        where s.risolta_il is null order by s.creata_il desc limit 100""")
                .query((r, n) -> new SegnalazioneAdmin(r.getLong(1), r.getLong(2), r.getString(3), r.getBoolean(4),
                        r.getString(5), r.getString(6), r.getString(7), istante(r.getTimestamp(8))))
                .list();
    }

    @Transactional
    public void risolvi(long id) {
        db.sql("update segnalazione set risolta_il = now() where id = ? and risolta_il is null").param(id).update();
    }

    /** Prima quelli senza risposta, poi gli altri; i più recenti in cima. */
    @Transactional(readOnly = true)
    public List<MessaggioAdmin> messaggi() {
        return db.sql("""
                        select id, email, oggetto, testo, creato_il, risposta, risposto_il from messaggio_assistenza
                        order by risposto_il is not null, creato_il desc limit 100""")
                .query((r, n) -> new MessaggioAdmin(r.getLong(1), r.getString(2), r.getString(3), r.getString(4),
                        istante(r.getTimestamp(5)), r.getString(6), istante(r.getTimestamp(7))))
                .list();
    }

    /** Salva la risposta e la spedisce per email (in sviluppo arriva in Mailpit). Si risponde una volta sola. */
    @Transactional
    public void rispondi(long id, String testo) {
        var messaggio = db.sql("""
                        update messaggio_assistenza set risposta = ?, risposto_il = now()
                        where id = ? and risposto_il is null returning email, oggetto, testo""")
                .params(testo, id)
                .query((r, n) -> new String[] {r.getString(1), r.getString(2), r.getString(3)})
                .optional()
                .orElseThrow(() -> ErroreApplicazione.conflitto("GIA_RISPOSTO",
                        "Questo messaggio non esiste o ha già una risposta", null));
        eventi.publishEvent(new EmailDaInviare(messaggio[0], "Re: " + messaggio[1],
                testo + "\n\nL'assistenza di FUNder\n\n--- Il tuo messaggio ---\n" + messaggio[2]));
    }

    private static Instant istante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }
}
