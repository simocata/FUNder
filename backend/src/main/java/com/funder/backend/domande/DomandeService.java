package com.funder.backend.domande;

import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.partecipazione.PartecipazioneService.Faccia;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le domande sotto un evento.
 * <ul>
 *   <li>tutti le leggono (anche senza account), con la risposta di chi organizza;</li>
 *   <li>chiede chi ha un account, ma non chi organizza; solo finché l'evento non è finito, e al massimo
 *       {@value #MAX_SENZA_RISPOSTA} domande ancora senza risposta per persona sullo stesso evento;</li>
 *   <li>risponde (e può correggere la risposta) solo chi organizza;</li>
 *   <li>una domanda la cancella chi l'ha scritta, chi organizza o un admin.</li>
 * </ul>
 * Chi organizza riceve un avviso nella campanella a ogni domanda, chi ha chiesto quando arriva la risposta.
 */
@Service
@RequiredArgsConstructor
public class DomandeService {

    static final int MAX_SENZA_RISPOSTA = 3;
    /** Quante domande mostra la pagina dell'evento (le più recenti). */
    static final int MAX_IN_PAGINA = 100;

    private final JdbcClient db;
    private final AvvisiService avvisi;
    private final Clock orologio;

    /** puoiCancellare: è tua, o l'evento è tuo, o sei admin. */
    public record Domanda(long id, Faccia autore, String testo, Instant creataIl, String risposta, Instant rispostaIl,
            boolean mia, boolean puoiCancellare) {
    }

    /** puoiChiedere: hai un account, non è un tuo evento e non è finito. puoiRispondere: l'evento è tuo. */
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
        boolean puoiChiedere = io != null && !organizzo && evento.pubblico() && !evento.finito();
        return new Domande(elenco, puoiChiedere, organizzo);
    }

    @Transactional
    public Domande chiedi(long eventoId, long io, String testo) {
        Evento evento = evento(eventoId, io, false);
        if (io == evento.organizzatoreId()) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_TUO", "È un tuo evento: qui rispondi alle domande degli altri", null);
        }
        if (!evento.pubblico()) {
            throw ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
        }
        if (evento.finito()) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_FINITO", "L'evento è finito: non si possono più fare domande", null);
        }
        long senzaRisposta = db.sql("select count(*) from domanda where evento_id = ? and account_id = ? and risposta is null")
                .params(eventoId, io).query(Long.class).single();
        if (senzaRisposta >= MAX_SENZA_RISPOSTA) {
            throw ErroreApplicazione.datiNonValidi("TROPPE_DOMANDE",
                    "Hai già " + MAX_SENZA_RISPOSTA + " domande in attesa di risposta su questo evento", "testo");
        }
        String pulito = testo.strip();
        db.sql("insert into domanda (evento_id, account_id, testo, creata_il) values (?, ?, ?, ?)")
                .params(eventoId, io, pulito, java.sql.Timestamp.from(orologio.instant())).update();
        String chi = db.sql("select coalesce(nome, '@' || username) from account where id = ?").param(io).query(String.class).single();
        avvisi.notifica(evento.organizzatoreId(), "%s chiede su «%s»: %s".formatted(chi, evento.titolo(), pulito),
                "/eventi/" + eventoId + "#domande");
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
            avvisi.notifica(autore, "Hanno risposto alla tua domanda su «%s»".formatted(evento.titolo()),
                    "/eventi/" + eventoId + "#domande");
        }
        return elenco(eventoId, io, false);
    }

    @Transactional
    public Domande cancella(long eventoId, long domandaId, long io, boolean admin) {
        Evento evento = evento(eventoId, io, admin);
        long autore = autore(eventoId, domandaId);
        if (autore != io && io != evento.organizzatoreId() && !admin) {
            throw ErroreApplicazione.vietato("NON_TUA", "Puoi cancellare solo le tue domande");
        }
        db.sql("delete from domanda where id = ?").param(domandaId).update();
        return elenco(eventoId, io, admin);
    }

    /** L'evento, se chi guarda lo può vedere (gli eventi nascosti li vedono solo chi organizza e gli admin). */
    private Evento evento(long eventoId, Long io, boolean admin) {
        Instant adesso = orologio.instant();
        Evento evento = db.sql("""
                        select e.id, e.titolo, e.organizzatore_id, e.visibile and not a.sospeso,
                               coalesce(e.fine, e.inizio) < ?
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
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("DOMANDA_NON_TROVATA", "Questa domanda non c'è più"));
    }

    private static ErroreApplicazione eventoNonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }
}
