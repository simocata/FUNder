package com.funder.backend.recensioni;

import com.funder.backend.account.UsernameService;
import com.funder.backend.avvisi.AvvisiService;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.partecipazione.PartecipazioneService.Faccia;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le recensioni degli eventi (la scheda «Recensioni» sotto l'evento).
 * <ul>
 *   <li>la scrive chi era iscritto (non in lista d'attesa) o ha risposto al sondaggio con "Ci vado" o "Forse";
 *       non chi organizza;</li>
 *   <li>si scrive da quando l'evento finisce fino a {@value #GIORNI_PER_VOTARE} giorni dopo; si può cambiare o togliere;</li>
 *   <li>tutti vedono la media e le recensioni, sull'evento e sul profilo di chi organizza;</li>
 *   <li>appena l'evento finisce, queste persone ricevono un avviso nella campanella per lasciare una recensione;</li>
 *   <li>finché si possono scrivere, chi organizza non può cancellare l'evento (se c'era qualcuno); dopo sì, ma le
 *       recensioni restano sul suo profilo (V23).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class RecensioniService {

    public static final int GIORNI_PER_VOTARE = 30;
    /** Quanti voti mostra la pagina dell'evento (i più recenti). */
    static final int MAX_IN_PAGINA = 50;
    /** Quanti voti recenti mostra il profilo. */
    static final int ULTIME_SUL_PROFILO = 5;

    private final JdbcClient db;
    private final AvvisiService avvisi;
    private final Clock orologio;
    private final UsernameService usernameService;

    public record Recensione(Faccia autore, int voto, String testo, Instant quando, boolean mia) {
    }

    /** conteggi: quanti voti da 1 a 5 (indice 0 = una stella). */
    public record Riepilogo(double media, long totale, long[] conteggi) {
    }

    /**
     * possoVotare: c'ero, l'evento è finito e non sono passati {@value #GIORNI_PER_VOTARE} giorni.
     * finito: l'evento è finito (prima della fine il riquadro non si mostra).
     */
    public record RecensioniEvento(Riepilogo riepilogo, List<Recensione> elenco, Recensione mia, boolean possoVotare,
            boolean finito) {
    }

    /** id: null se l'evento è stato cancellato (la sua pagina non c'è più, la recensione sì). */
    public record EventoBreve(Long id, String titolo) {
    }

    /**
     * daTogliere: solo per le recensioni rimaste da un evento cancellato, e solo a chi le può togliere (chi l'ha scritta
     * o un admin); altrimenti null. Le altre si tolgono dalla pagina dell'evento.
     */
    public record RecensioneProfilo(Faccia autore, int voto, String testo, Instant quando, EventoBreve evento,
            Long daTogliere) {
    }

    public record RecensioniProfilo(Riepilogo riepilogo, List<RecensioneProfilo> ultime) {
    }

    private record Evento(long id, String titolo, long organizzatoreId, boolean pubblico, Instant termine) {
    }

    /** Condizione SQL: l'account :io era iscritto all'evento :evento (non in lista d'attesa) o ha risposto "Ci vado". */
    private static final String C_ERA = """
            exists (select 1 from iscrizione i where i.evento_id = :evento and i.account_id = :io and not i.in_attesa)
            or exists (select 1 from partecipazione p where p.evento_id = :evento and p.account_id = :io
                       and p.risposta = 'SI')""";

    /** Gli autori sospesi non contano. */
    private static final String AUTORI_ATTIVI = "join account a on a.id = r.account_id and not a.sospeso";

    private static final String DI_UN_EVENTO = "(select account_id, voto from recensione where evento_id = :chi) r";

    /** Tutte quelle di chi organizza: dei suoi eventi visibili e di quelli finiti che poi ha cancellato. */
    private static final String DI_UN_PROFILO = """
            (select x.account_id, x.voto, x.testo, x.modificata_il, e.id as evento_id, e.titolo, null::bigint as rimasta
             from recensione x join evento e on e.id = x.evento_id
             where e.organizzatore_id = :chi and e.visibile
             union all
             select account_id, voto, testo, modificata_il, null, titolo_evento, id
             from recensione_rimasta where organizzatore_id = :chi) r""";

    @Transactional(readOnly = true)
    public RecensioniEvento evento(long eventoId, Long io, boolean admin) {
        Evento evento = trova(eventoId, io, admin);
        Riepilogo riepilogo = riepilogo(DI_UN_EVENTO, eventoId);
        List<Recensione> elenco = db.sql("""
                        select a.username, a.nome, a.foto, r.voto, r.testo, r.modificata_il, r.account_id
                        from recensione r %s
                        where r.evento_id = :evento
                        order by (r.testo is not null) desc, r.modificata_il desc
                        limit :quante""".formatted(AUTORI_ATTIVI))
                .param("evento", eventoId).param("quante", MAX_IN_PAGINA)
                .query((r, n) -> new Recensione(faccia(r), r.getInt(4), r.getString(5), r.getTimestamp(6).toInstant(),
                        io != null && r.getLong(7) == io))
                .list();
        Recensione mia = io == null ? null : db.sql("""
                        select a.username, a.nome, a.foto, r.voto, r.testo, r.modificata_il
                        from recensione r join account a on a.id = r.account_id
                        where r.evento_id = ? and r.account_id = ?""")
                .params(eventoId, io)
                .query((r, n) -> new Recensione(faccia(r), r.getInt(4), r.getString(5), r.getTimestamp(6).toInstant(), true))
                .optional().orElse(null);
        Instant adesso = orologio.instant();
        boolean finito = evento.termine().isBefore(adesso);
        boolean possoVotare = io != null && puòVotare(evento, io, adesso);
        return new RecensioniEvento(riepilogo, elenco, mia, possoVotare, finito);
    }

    @Transactional
    public RecensioniEvento vota(long eventoId, long io, int voto, String testo) {
        Evento evento = trova(eventoId, io, false);
        Instant adesso = orologio.instant();
        if (io == evento.organizzatoreId()) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_TUO", "È un tuo evento: la recensione la lasciano gli altri", null);
        }
        if (!evento.pubblico()) {
            throw ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
        }
        if (!evento.termine().isBefore(adesso)) {
            throw ErroreApplicazione.datiNonValidi("NON_ANCORA_FINITO", "Potrai lasciare una recensione quando l'evento sarà finito", null);
        }
        if (evento.termine().plus(Duration.ofDays(GIORNI_PER_VOTARE)).isBefore(adesso)) {
            throw ErroreApplicazione.datiNonValidi("TROPPO_TARDI",
                    "Le recensioni si lasciano fino a " + GIORNI_PER_VOTARE + " giorni dopo l'evento", null);
        }
        if (!emailConfermata(io)) { // altrimenti bastano pochi account inventati per rovinare la media di qualcuno
            throw ErroreApplicazione.vietato("EMAIL_NON_VERIFICATA", "Conferma la tua email prima di lasciare una recensione");
        }
        if (!c_era(eventoId, io)) {
            throw ErroreApplicazione.vietato("NON_C_ERI",
                    "La recensione la lascia chi si era iscritto o aveva risposto «Ci vado»");
        }
        String pulito = testo == null || testo.isBlank() ? null : testo.strip();
        Timestamp ora = Timestamp.from(adesso);
        db.sql("""
                        insert into recensione (evento_id, account_id, voto, testo, creata_il, modificata_il)
                        values (?, ?, ?, ?, ?, ?)
                        on conflict (evento_id, account_id)
                        do update set voto = excluded.voto, testo = excluded.testo, modificata_il = excluded.modificata_il""")
                .params(eventoId, io, voto, pulito, ora, ora).update();
        return evento(eventoId, io, false);
    }

    @Transactional
    public RecensioniEvento togli(long eventoId, long io) {
        trova(eventoId, io, false);
        db.sql("delete from recensione where evento_id = ? and account_id = ?").params(eventoId, io).update();
        return evento(eventoId, io, false);
    }

    /** I voti agli eventi pubblici organizzati da questo profilo. io: null se chi guarda non ha fatto l'accesso. */
    @Transactional(readOnly = true)
    public RecensioniProfilo profilo(String username, Long io, boolean admin) {
        Long organizzatore = usernameService.diChiE(username)
                .filter(id -> db.sql("select not sospeso from account where id = ?").param(id).query(Boolean.class).single())
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("PROFILO_NON_TROVATO", "Questo profilo non esiste"));
        Riepilogo riepilogo = riepilogo(DI_UN_PROFILO, organizzatore);
        List<RecensioneProfilo> ultime = db.sql("""
                        select a.username, a.nome, a.foto, r.voto, r.testo, r.modificata_il, r.evento_id, r.titolo,
                               r.rimasta, r.account_id
                        from %s %s
                        where r.testo is not null
                        order by r.modificata_il desc
                        limit :quante""".formatted(DI_UN_PROFILO, AUTORI_ATTIVI))
                .param("chi", organizzatore).param("quante", ULTIME_SUL_PROFILO)
                .query((r, n) -> new RecensioneProfilo(faccia(r), r.getInt(4), r.getString(5), r.getTimestamp(6).toInstant(),
                        new EventoBreve(r.getObject(7, Long.class), r.getString(8)),
                        admin || (io != null && r.getLong(10) == io) ? r.getObject(9, Long.class) : null))
                .list();
        return new RecensioniProfilo(riepilogo, ultime);
    }

    // ── Quando l'evento finito viene cancellato ──

    /** Vero se almeno una persona, oltre a chi organizza, può avere qualcosa da dire sull'evento. */
    @Transactional(readOnly = true)
    public boolean qualcunoCera(long eventoId) {
        return db.sql("""
                        select exists (select 1 from iscrizione where evento_id = :evento and not in_attesa)
                            or exists (select 1 from partecipazione p join evento e on e.id = p.evento_id
                                       where e.id = :evento and p.risposta = 'SI' and p.account_id <> e.organizzatore_id)""")
                .param("evento", eventoId).query(Boolean.class).single();
    }

    /**
     * Le recensioni di un evento finito restano sul profilo di chi lo organizzava: altrimenti basterebbe cancellarlo
     * per far sparire quelle brutte. Da chiamare PRIMA di cancellarlo. Quelle di un evento nascosto non si vedevano:
     * se ne vanno con lui.
     */
    @Transactional
    public void conserva(long eventoId) {
        db.sql("""
                        insert into recensione_rimasta (organizzatore_id, account_id, titolo_evento, voto, testo, creata_il, modificata_il)
                        select e.organizzatore_id, r.account_id, e.titolo, r.voto, r.testo, r.creata_il, r.modificata_il
                        from recensione r join evento e on e.id = r.evento_id
                        where e.id = ? and e.visibile""").param(eventoId).update();
    }

    /** Una recensione rimasta la toglie chi l'ha scritta, o un admin (e allora chi l'ha scritta riceve un avviso). */
    @Transactional
    public void togliRimasta(long id, long io, boolean admin) {
        record Rimasta(long autore, String titolo) {
        }
        Rimasta rimasta = db.sql("select account_id, titolo_evento from recensione_rimasta where id = ?").param(id)
                .query((r, n) -> new Rimasta(r.getLong(1), r.getString(2))).optional()
                .filter(r -> admin || r.autore() == io)
                .orElseThrow(() -> ErroreApplicazione.nonTrovato("RECENSIONE_NON_TROVATA", "Questa recensione non c'è più"));
        db.sql("delete from recensione_rimasta where id = ?").param(id).update();
        if (rimasta.autore() != io) {
            avvisi.notifica(rimasta.autore(),
                    "La tua recensione di «%s» è stata tolta perché non rispettava le regole".formatted(rimasta.titolo()), null);
        }
    }

    // ── L'avviso a fine evento ──

    /**
     * Ogni quarto d'ora: per gli eventi appena finiti (da meno di 3 giorni), un avviso a chi era iscritto
     * o ha risposto "Ci vado", cioè a chi può davvero scriverla: «… è finito: lascia una recensione». Una volta sola per evento.
     */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT15M")
    @Transactional
    public void avvisaFineEvento() {
        Instant adesso = orologio.instant();
        List<Long> daChiedere = db.sql("""
                        select e.id from evento e join account a on a.id = e.organizzatore_id
                        where e.visibile and not a.sospeso and e.com_e_andata_chiesto_il is null
                          and e.termine <= ?
                          and e.termine > ?""")
                .params(Timestamp.from(adesso), Timestamp.from(adesso.minus(Duration.ofDays(3))))
                .query(Long.class).list();
        for (long id : daChiedere) {
            db.sql("update evento set com_e_andata_chiesto_il = ? where id = ?").params(Timestamp.from(adesso), id).update();
            String titolo = db.sql("select titolo from evento where id = ?").param(id).query(String.class).single();
            List<Long> cerano = db.sql("""
                            select a.id from account a
                            where not a.sospeso and a.email_verificata and a.id in (
                              select account_id from iscrizione where evento_id = :evento and not in_attesa
                              union select account_id from partecipazione where evento_id = :evento and risposta = 'SI')
                              and a.id <> (select organizzatore_id from evento where id = :evento)""")
                    .param("evento", id).query(Long.class).list();
            for (long persona : cerano) {
                avvisi.notifica(persona, "«%s» è finito: lascia una recensione".formatted(titolo),
                        "/eventi/" + id + "#recensioni");
            }
        }
    }

    // ── Aiuti ──

    private Riepilogo riepilogo(String recensioni, long chi) {
        long[] conteggi = new long[5];
        db.sql("select r.voto, count(*) from %s %s group by r.voto".formatted(recensioni, AUTORI_ATTIVI))
                .param("chi", chi)
                .query((r, n) -> conteggi[r.getInt(1) - 1] = r.getLong(2))
                .list();
        long totale = 0;
        long somma = 0;
        for (int i = 0; i < 5; i++) {
            totale += conteggi[i];
            somma += conteggi[i] * (i + 1);
        }
        double media = totale == 0 ? 0 : Math.round(somma * 10.0 / totale) / 10.0;
        return new Riepilogo(media, totale, conteggi);
    }

    private boolean puòVotare(Evento evento, long io, Instant adesso) {
        return io != evento.organizzatoreId() && evento.pubblico() && evento.termine().isBefore(adesso)
                && !evento.termine().plus(Duration.ofDays(GIORNI_PER_VOTARE)).isBefore(adesso) && emailConfermata(io) && c_era(evento.id(), io);
    }

    private boolean emailConfermata(long io) {
        return db.sql("select email_verificata from account where id = ?").param(io).query(Boolean.class).optional().orElse(false);
    }

    private boolean c_era(long eventoId, long io) {
        return db.sql("select " + C_ERA).param("evento", eventoId).param("io", io).query(Boolean.class).single();
    }

    /** L'evento, se chi guarda lo può vedere (quelli nascosti solo chi organizza e gli admin). */
    private Evento trova(long eventoId, Long io, boolean admin) {
        Evento evento = db.sql("""
                        select e.id, e.titolo, e.organizzatore_id, e.visibile and not a.sospeso, e.termine
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ?""")
                .param(eventoId)
                .query((r, n) -> new Evento(r.getLong(1), r.getString(2), r.getLong(3), r.getBoolean(4),
                        r.getTimestamp(5).toInstant()))
                .optional()
                .orElseThrow(RecensioniService::nonTrovato);
        if (!evento.pubblico() && !(io != null && io == evento.organizzatoreId()) && !admin) {
            throw nonTrovato();
        }
        return evento;
    }

    private static Faccia faccia(ResultSet r) throws SQLException {
        return new Faccia(r.getString(1), r.getString(2), r.getString(3) == null ? null : "/media/" + r.getString(3));
    }

    private static ErroreApplicazione nonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }
}
