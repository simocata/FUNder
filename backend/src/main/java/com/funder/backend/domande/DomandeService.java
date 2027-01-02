package com.funder.backend.domande;

import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.partecipazione.PartecipazioneService.Faccia;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * I commenti (e le domande) sotto un evento: la scheda «Commenti» della pagina dell'evento.
 * <ul>
 *   <li>tutti li leggono (anche senza account), con la risposta di chi organizza;</li>
 *   <li>scrive chi ha un account con l'email confermata, ma non chi organizza (lui risponde), anche a evento finito;
 *       al massimo {@value #MAX_PER_PERSONA} commenti per persona sullo stesso evento;</li>
 *   <li>risponde (e può correggere la risposta) solo chi organizza;</li>
 *   <li>un commento lo cancella chi l'ha scritto, chi organizza o un admin.</li>
 * </ul>
 * Chi organizza riceve un avviso nella campanella a ogni commento; chi ha scritto quando arriva la risposta
 * o quando il suo commento viene tolto da altri.
 */
@Service
@RequiredArgsConstructor
public class DomandeService {

    static final int MAX_PER_PERSONA = 10;
    /** Quante domande mostra la pagina dell'evento (le più recenti). */
    static final int MAX_IN_PAGINA = 100;
    /** Lo stesso commento riscritto entro questo tempo è un doppione (due clic, la connessione lenta). */
    static final Duration DOPPIONE_ENTRO = Duration.ofMinutes(10);

    private final JdbcClient db;
    private final AvvisiService avvisi;
    private final Clock orologio;

    /** puoiCancellare: è tua, o l'evento è tuo, o sei admin. */
    public record Domanda(long id, Faccia autore, String testo, Instant creataIl, String risposta, Instant rispostaIl,
            boolean mia, boolean puoiCancellare) {
    }

    /** puoiChiedere: hai un account e non è un tuo evento. puoiRispondere: l'evento è tuo. */
    public record Domande(List<Domanda> elenco, boolean puoiChiedere, boolean puoiRispondere) {
    }

    private record Evento(long id, String titolo, long organizzatoreId, boolean pubblico, boolean finito) {
    }

    /** io: null se chi guarda non ha fatto l'accesso. */
    @Transactional(readOnly = true)
    public Domande elenco(long eventoId, Long io, boolean admin) {
        Evento evento = evento(eventoId, io, admin);
        boolean organizzo = io != null && io == evento.organizzatoreId();
        List<Domanda> elenco = db.sql("""
                        select d.id, a.username, a.nome, a.foto, d.testo, d.creata_il, d.risposta, d.risposta_il,
                               d.account_id
                        from domanda d join account a on a.id = d.account_id
                        where d.evento_id = ? and not a.sospeso
                        order by d.creata_il desc, d.id desc
                        limit ?""")
                .params(eventoId, MAX_IN_PAGINA)
                .query((r, n) -> {
                    boolean mia = io != null && r.getLong(9) == io;
                    return new Domanda(r.getLong(1),
                            new Faccia(r.getString(2), r.getString(3), r.getString(4) == null ? null : "/media/" + r.getString(4)),
                            r.getString(5), r.getTimestamp(6).toInstant(), r.getString(7),
                            r.getTimestamp(8) == null ? null : r.getTimestamp(8).toInstant(),
                            mia, mia || organizzo || admin);
                })
                .list();
        boolean puoiChiedere = io != null && !organizzo && evento.pubblico();
        return new Domande(elenco, puoiChiedere, organizzo);
    }

    @Transactional
    public Domande chiedi(long eventoId, long io, String testo) {
        Evento evento = evento(eventoId, io, false);
        if (io == evento.organizzatoreId()) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_TUO", "È un tuo evento: qui rispondi ai commenti degli altri", null);
        }
        if (!evento.pubblico()) {
            throw ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
        }
        // Un commento alla volta per persona: due richieste insieme farebbero un doppione
        boolean emailConfermata = db.sql("select email_verificata from account where id = ? for no key update")
                .param(io).query(Boolean.class).single();
        if (!emailConfermata) { // altrimenti bastano account inventati per riempire un evento di commenti
            throw ErroreApplicazione.vietato("EMAIL_NON_VERIFICATA", "Conferma la tua email prima di commentare");
        }
        long giàScritti = db.sql("select count(*) from domanda where evento_id = ? and account_id = ?")
                .params(eventoId, io).query(Long.class).single();
        if (giàScritti >= MAX_PER_PERSONA) {
            throw ErroreApplicazione.datiNonValidi("TROPPI_COMMENTI",
                    "Hai già scritto " + MAX_PER_PERSONA + " commenti su questo evento", "testo");
        }
        String pulito = testo.strip();
        Instant adesso = orologio.instant();
        boolean doppione = db.sql("""
                        select exists (select 1 from domanda where evento_id = ? and account_id = ?
                                       and lower(testo) = lower(?) and creata_il > ?)""")
                .params(eventoId, io, pulito, java.sql.Timestamp.from(adesso.minus(DOPPIONE_ENTRO))).query(Boolean.class).single();
        if (doppione) {
            throw ErroreApplicazione.conflitto("COMMENTO_DOPPIO", "Hai appena scritto questo commento", "testo");
        }
        db.sql("insert into domanda (evento_id, account_id, testo, creata_il) values (?, ?, ?, ?)")
                .params(eventoId, io, pulito, java.sql.Timestamp.from(adesso)).update();
        String chi = db.sql("select coalesce(nome, '@' || username) from account where id = ?").param(io).query(String.class).single();
        avvisi.notifica(evento.organizzatoreId(), "%s ha commentato «%s»: %s".formatted(chi, evento.titolo(), pulito),
                "/eventi/" + eventoId + "#commenti");
        return elenco(eventoId, io, false);
    }

    @Transactional
    public Domande rispondi(long eventoId, long domandaId, long io, String risposta) {
        Evento evento = evento(eventoId, io, false);
        if (io != evento.organizzatoreId()) {
            throw ErroreApplicazione.vietato("NON_ORGANIZZI", "Risponde solo chi organizza l'evento");
        }
        Long autore = autore(eventoId, domandaId);
        boolean primaRisposta = db.sql("select risposta is null from domanda where id = ?").param(domandaId).query(Boolean.class).single();
        db.sql("update domanda set risposta = ?, risposta_il = ? where id = ?")
                .params(risposta.strip(), java.sql.Timestamp.from(orologio.instant()), domandaId).update();
        if (primaRisposta) {
            avvisi.notifica(autore, "Hanno risposto al tuo commento su «%s»".formatted(evento.titolo()),
                    "/eventi/" + eventoId + "#commenti");
        }
        return elenco(eventoId, io, false);
    }

    @Transactional
    public Domande cancella(long eventoId, long domandaId, long io, boolean admin) {
        Evento evento = evento(eventoId, io, admin);
        long autore = autore(eventoId, domandaId);
        if (autore != io && io != evento.organizzatoreId() && !admin) {
            throw ErroreApplicazione.vietato("NON_TUA", "Puoi cancellare solo i tuoi commenti");
        }
        String testo = db.sql("select testo from domanda where id = ?").param(domandaId).query(String.class).single();
        db.sql("delete from domanda where id = ?").param(domandaId).update();
        if (autore != io && evento.pubblico()) { // tolto da altri: chi l'ha scritto non deve scoprirlo da solo
            avvisi.notifica(autore, io == evento.organizzatoreId()
                            ? "Chi organizza «%s» ha tolto il tuo commento: %s".formatted(evento.titolo(), testo)
                            : "Il tuo commento su «%s» è stato tolto perché non rispettava le regole".formatted(evento.titolo()),
                    "/eventi/" + eventoId + "#commenti");
        }
        return elenco(eventoId, io, admin);
    }

    /** L'evento, se chi guarda lo può vedere (gli eventi nascosti li vedono solo chi organizza e gli admin). */
    private Evento evento(long eventoId, Long io, boolean admin) {
        Instant adesso = orologio.instant();
        Evento evento = db.sql("""
                        select e.id, e.titolo, e.organizzatore_id, e.visibile and not a.sospeso,
                               e.termine < ?
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ?""")
                .params(java.sql.Timestamp.from(adesso), eventoId)
                .query((r, n) -> new Evento(r.getLong(1), r.getString(2), r.getLong(3), r.getBoolean(4), r.getBoolean(5)))
                .optional()
                .orElseThrow(DomandeService::eventoNonTrovato);
        boolean organizzo = io != null && io == evento.organizzatoreId();
        if (!evento.pubblico() && !organizzo && !admin) {
            throw eventoNonTrovato();
        }
        return evento;
    }

    private long autore(long eventoId, long domandaId) {
        return db.sql("select account_id from domanda where id = ? and evento_id = ?")
                .params(domandaId, eventoId).query(Long.class).optional()
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("COMMENTO_NON_TROVATO", "Questo commento non c'è più"));
    }

    private static ErroreApplicazione eventoNonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }
}
