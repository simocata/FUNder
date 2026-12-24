package com.funder.backend.assistenza;

import com.funder.backend.avvisi.AvvisiService;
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
    /** I motivi per un commento o una recensione. */
    static final Set<String> MOTIVI_CONTENUTI = Set.of("Offensivo o volgare", "Spam o pubblicità", "Falso o fuorviante",
            "Altro");

    private final JdbcClient db;
    private final ApplicationEventPublisher eventi;
    private final AvvisiService avvisi;

    public record Riepilogo(long utenti, long eventiInProgramma, long visite, long cuori, long segnalazioniAperte,
                            long messaggiDaLeggere) {
    }

    /**
     * tipo: EVENTO, COMMENTO o RECENSIONE. Per commenti e recensioni: contenuto (il testo, o il voto se manca)
     * e autore (lo username di chi l'ha scritto).
     */
    public record SegnalazioneAdmin(long id, long eventoId, String titolo, boolean visibile, String motivo,
                                    String dettagli, String chi, Instant creataIl, String tipo, String contenuto,
                                    String autore, Integer voto) {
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

    /** Un commento sotto un evento che si vede; il proprio non si segnala. */
    @Transactional
    public void segnalaCommento(long eventoId, long domandaId, long io, AssistenzaController.Segnalazione segnalazione) {
        controllaMotivo(segnalazione);
        Long autore = db.sql("""
                        select d.account_id from domanda d
                        join evento e on e.id = d.evento_id and e.visibile
                        join account o on o.id = e.organizzatore_id and not o.sospeso
                        join account a on a.id = d.account_id and not a.sospeso
                        where d.id = ? and d.evento_id = ?""")
                .params(domandaId, eventoId).query(Long.class).optional()
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("COMMENTO_NON_TROVATO", "Questo commento non c'è più"));
        if (autore == io) {
            throw ErroreApplicazione.datiNonValidi("TUO", "È un tuo commento: se vuoi, cancellalo", null);
        }
        db.sql("""
                        insert into segnalazione (evento_id, account_id, motivo, dettagli, domanda_id)
                        values (?, ?, ?, ?, ?) on conflict do nothing""")
                .params(eventoId, io, segnalazione.motivo(), dettagli(segnalazione), domandaId).update();
    }

    /** La recensione di username sotto un evento che si vede; la propria non si segnala. */
    @Transactional
    public void segnalaRecensione(long eventoId, String username, long io, AssistenzaController.Segnalazione segnalazione) {
        controllaMotivo(segnalazione);
        Long autore = db.sql("""
                        select r.account_id from recensione r
                        join evento e on e.id = r.evento_id and e.visibile
                        join account o on o.id = e.organizzatore_id and not o.sospeso
                        join account a on a.id = r.account_id and not a.sospeso
                        where r.evento_id = ? and lower(a.username) = lower(?)""")
                .params(eventoId, username).query(Long.class).optional()
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("RECENSIONE_NON_TROVATA", "Questa recensione non c'è più"));
        if (autore == io) {
            throw ErroreApplicazione.datiNonValidi("TUA", "È la tua recensione: se vuoi, cancellala", null);
        }
        db.sql("""
                        insert into segnalazione (evento_id, account_id, motivo, dettagli, recensione_di)
                        values (?, ?, ?, ?, ?) on conflict do nothing""")
                .params(eventoId, io, segnalazione.motivo(), dettagli(segnalazione), autore).update();
    }

    /**
     * L'admin cancella il commento o la recensione segnalati (e con loro le segnalazioni collegate).
     * Chi l'aveva scritto riceve un avviso.
     */
    @Transactional
    public void cancellaContenuto(long id) {
        var segnalata = db.sql("""
                        select s.evento_id, s.domanda_id, s.recensione_di, d.account_id, e.titolo
                        from segnalazione s join evento e on e.id = s.evento_id
                        left join domanda d on d.id = s.domanda_id
                        where s.id = ? and (s.domanda_id is not null or s.recensione_di is not null)""")
                .param(id)
                .query((r, n) -> new Object[] {r.getLong(1), r.getObject(2, Long.class), r.getObject(3, Long.class),
                        r.getObject(4, Long.class), r.getString(5)})
                .optional()
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("SEGNALAZIONE_NON_TROVATA",
                        "Questa segnalazione non c'è più o non riguarda un commento o una recensione"));
        long eventoId = (Long) segnalata[0];
        String titolo = (String) segnalata[4];
        if (segnalata[1] != null) {
            db.sql("delete from domanda where id = ?").param(segnalata[1]).update();
            avvisi.notifica((Long) segnalata[3],
                    "Il tuo commento su «%s» è stato tolto perché non rispettava le regole".formatted(titolo),
                    "/eventi/" + eventoId + "#commenti");
        } else {
            db.sql("delete from recensione where evento_id = ? and account_id = ?").params(eventoId, segnalata[2]).update();
            avvisi.notifica((Long) segnalata[2],
                    "La tua recensione di «%s» è stata tolta perché non rispettava le regole".formatted(titolo),
                    "/eventi/" + eventoId + "#recensioni");
        }
    }

    private static void controllaMotivo(AssistenzaController.Segnalazione segnalazione) {
        if (!MOTIVI_CONTENUTI.contains(segnalazione.motivo())) {
            throw ErroreApplicazione.datiNonValidi("MOTIVO_NON_VALIDO", "Scegli il motivo", "motivo");
        }
    }

    private static String dettagli(AssistenzaController.Segnalazione segnalazione) {
        return segnalazione.dettagli() == null || segnalazione.dettagli().isBlank() ? null : segnalazione.dettagli().strip();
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
                        select s.id, e.id, e.titolo, e.visibile, s.motivo, s.dettagli, a.username, s.creata_il,
                               case when s.domanda_id is not null then 'COMMENTO'
                                    when s.recensione_di is not null then 'RECENSIONE' else 'EVENTO' end,
                               coalesce(d.testo, r.testo), coalesce(ad.username, ar.username), r.voto
                        from segnalazione s join evento e on e.id = s.evento_id
                        left join account a on a.id = s.account_id
                        left join domanda d on d.id = s.domanda_id
                        left join account ad on ad.id = d.account_id
                        left join recensione r on r.evento_id = s.evento_id and r.account_id = s.recensione_di
                        left join account ar on ar.id = r.account_id
                        where s.risolta_il is null order by s.creata_il desc limit 100""")
                .query((r, n) -> new SegnalazioneAdmin(r.getLong(1), r.getLong(2), r.getString(3), r.getBoolean(4),
                        r.getString(5), r.getString(6), r.getString(7), istante(r.getTimestamp(8)), r.getString(9),
                        r.getString(10), r.getString(11), r.getObject(12, Integer.class)))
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
