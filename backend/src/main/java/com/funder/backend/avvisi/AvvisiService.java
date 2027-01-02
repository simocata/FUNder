package com.funder.backend.avvisi;

import com.funder.backend.email.EmailDaInviare;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gli avvisi: la campanella sul sito (tabella notifica) e le email che riportano la gente su FUNder.
 * <ul>
 *   <li>un profilo che segui, con la campanella accesa, pubblica uno o più eventi;</li>
 *   <li>un evento con la campanella accesa (o a cui sei iscritto) cambia data, luogo o prezzo, viene cancellato
 *       o sparisce perché chi lo organizza è stato sospeso;</li>
 *   <li>promemoria il giorno prima (a chi ha messo il cuore o ha detto "Ci vado");</li>
 *   <li>il giovedì, il riepilogo del weekend;</li>
 *   <li>i messaggi di chi organizza agli iscritti.</li>
 * </ul>
 * Le email partono solo dopo che il database ha salvato tutto (vedi ServizioEmail) e solo a chi ha confermato l'email.
 * Gli avvisi sui nuovi eventi e sui cambiamenti li riunisce prima {@link AvvisiInAttesa}.
 */
@Service
@RequiredArgsConstructor
public class AvvisiService {

    static final ZoneId ROMA = ZoneId.of("Europe/Rome");
    static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("EEEE d MMMM 'alle' HH:mm", Locale.ITALIAN).withZone(ROMA);
    /** Quanti avvisi tiene la campanella per persona (i più vecchi si cancellano). */
    static final int MAX_IN_CAMPANELLA = 30;
    /** Eventi nel riepilogo del giovedì. */
    static final int EVENTI_NEL_RIEPILOGO = 5;

    private final JdbcClient db;
    private final ApplicationEventPublisher eventi;

    @Value("${funder.sito.indirizzo}")
    private String indirizzoSito;

    public record Notifica(long id, String testo, String link, boolean letta, Instant creatoIl) {
    }

    public record Campanella(long nonLette, List<Notifica> elenco) {
    }

    /** Un destinatario: chi è e se vuole l'email per quel tipo di avviso. */
    private record Persona(long id, String username, String email, boolean vuoleEmail) {
    }

    private record EventoBreve(long id, String titolo, Instant inizio, String luogo, String organizzatore) {
    }

    // ── La campanella ──

    @Transactional(readOnly = true)
    public Campanella campanella(long accountId) {
        List<Notifica> elenco = db.sql("""
                        select id, testo, link, letta, creato_il from notifica
                        where account_id = ? order by creato_il desc, id desc limit ?""")
                .params(accountId, MAX_IN_CAMPANELLA)
                .query((r, n) -> new Notifica(r.getLong(1), r.getString(2), r.getString(3), r.getBoolean(4),
                        r.getTimestamp(5).toInstant()))
                .list();
        long nonLette = db.sql("select count(*) from notifica where account_id = ? and not letta")
                .param(accountId).query(Long.class).single();
        return new Campanella(nonLette, elenco);
    }

    @Transactional
    public void segnaLette(long accountId) {
        db.sql("update notifica set letta = true where account_id = ? and not letta").param(accountId).update();
    }

    /** Pulizia: la campanella tiene gli ultimi avvisi, e nessuno più vecchio di 90 giorni. Ogni notte. */
    @Scheduled(cron = "0 30 3 * * *", zone = "Europe/Rome")
    @Transactional
    public void pulisci() {
        db.sql("delete from notifica where creato_il < now() - interval '90 days'").update();
        db.sql("""
                delete from notifica n where n.id in (
                  select id from (select id, row_number() over (partition by account_id order by creato_il desc, id desc) as posto
                                  from notifica) t
                  where t.posto > :massimo)""").param("massimo", MAX_IN_CAMPANELLA).update();
    }

    /** Un avviso nella campanella di una persona (link: percorso del sito, es. /eventi/12). */
    public void notifica(long accountId, String testo, String link) {
        db.sql("insert into notifica (account_id, testo, link) values (?, ?, ?)")
                .params(accountId, taglia(testo, 300), link).update();
    }

    // ── Nuovi eventi da un profilo che segui ──

    /** Gli eventi pubblicati da poco da un profilo, in un avviso solo. Uno: il link va all'evento; di più: al profilo. */
    @Transactional
    void nuoviEventi(long organizzatoreId, List<Long> ids) {
        List<EventoBreve> nuovi = ids.stream().map(this::evento).toList();
        EventoBreve primo = nuovi.getFirst();
        boolean unoSolo = nuovi.size() == 1;
        String testo = unoSolo ? "%s ha pubblicato «%s»".formatted(primo.organizzatore(), primo.titolo())
                : "%s ha pubblicato %d eventi: %s".formatted(primo.organizzatore(), nuovi.size(),
                        nuovi.stream().map(e -> "«" + e.titolo() + "»").collect(Collectors.joining(", ")));
        String link = unoSolo ? "/eventi/" + primo.id()
                : "/@" + db.sql("select username from account where id = ?").param(organizzatoreId).query(String.class).single();
        String elenco = nuovi.stream().map(e -> "%s\n%s, a %s\n%s/eventi/%d\n".formatted(e.titolo(), QUANDO.format(e.inizio()),
                e.luogo(), indirizzoSito, e.id())).collect(Collectors.joining("\n"));
        List<Persona> seguaci = db.sql("""
                        select a.id, a.username, a.email, a.avvisi_nuovi_eventi and a.email_verificata
                        from segue s join account a on a.id = s.seguace_id
                        where s.seguito_id = ? and s.campanella and not a.sospeso""")
                .param(organizzatoreId).query(this::persona).list();
        for (Persona p : seguaci) {
            notifica(p.id(), testo, link);
            if (p.vuoleEmail()) {
                email(p, unoSolo ? "Nuovo evento: " + primo.titolo() : "%d nuovi eventi di %s".formatted(nuovi.size(), primo.organizzatore()),
                        "%s, che segui su FUNder, ha pubblicato %s:\n\n%s".formatted(primo.organizzatore(),
                                unoSolo ? "un nuovo evento" : nuovi.size() + " nuovi eventi", elenco), "avvisi sui nuovi eventi");
            }
        }
    }

    // ── Un evento che ti interessa cambia o viene cancellato ──

    /** Data, luogo o prezzo cambiati: avvisa gli iscritti e chi ha la campanella dell'evento accesa. */
    @Transactional
    void eventoCambiato(long eventoId, String cosaCambia) {
        EventoBreve evento = evento(eventoId);
        String testo = "«%s» è cambiato: %s".formatted(evento.titolo(), cosaCambia);
        for (Persona p : campanellaAccesa(eventoId)) {
            notifica(p.id(), testo, "/eventi/" + eventoId);
            if (p.vuoleEmail()) {
                email(p, "Cambiamento: " + evento.titolo(), """
                        un evento che ti interessa è cambiato: %s.

                        %s
                        %s, a %s
                        %s/eventi/%d
                        """.formatted(cosaCambia, evento.titolo(), QUANDO.format(evento.inizio()), evento.luogo(),
                        indirizzoSito, eventoId), null);
            }
        }
    }

    /**
     * L'evento si è spostato: promemoria e "com'è andata?" devono ripartire con la data nuova.
     * Se inizia entro 24 ore il promemoria non si ripete: la data nuova è già scritta nell'avviso del cambiamento.
     */
    @Transactional
    public void dataSpostata(long eventoId) {
        db.sql("""
                        update evento set
                          promemoria_inviato_il = case when inizio > now() + interval '24 hours' then null else promemoria_inviato_il end,
                          promemoria_interessati_il = case when inizio > now() + interval '24 hours' then null else promemoria_interessati_il end,
                          com_e_andata_chiesto_il = case when termine > now() then null else com_e_andata_chiesto_il end
                        where id = ?""").param(eventoId).update();
    }

    /** Da chiamare PRIMA di cancellare l'evento (dopo non si saprebbe più chi era interessato). */
    @Transactional
    public void eventoCancellato(long eventoId) {
        EventoBreve evento = evento(eventoId);
        // Se la data era appena cambiata e non l'avevamo ancora detto, chi legge conosce quella di prima
        Instant inizio = db.sql("select inizio from evento_cambiato where evento_id = ?").param(eventoId)
                .query((r, n) -> r.getTimestamp(1).toInstant()).optional().orElse(evento.inizio());
        String testo = "«%s» di %s è stato cancellato".formatted(evento.titolo(), QUANDO.format(inizio));
        for (Persona p : campanellaAccesa(eventoId)) {
            notifica(p.id(), testo, null);
            if (p.vuoleEmail()) {
                email(p, "Cancellato: " + evento.titolo(), """
                        purtroppo un evento che ti interessava è stato cancellato:

                        %s
                        era previsto %s, a %s.
                        """.formatted(evento.titolo(), QUANDO.format(inizio), evento.luogo()), null);
            }
        }
    }

    /** Da chiamare PRIMA di cancellare un account: i suoi eventi non ancora finiti spariscono con lui. */
    @Transactional
    public void organizzatoreSeNeVa(long accountId) {
        db.sql("select id from evento where organizzatore_id = ? and termine >= now()")
                .param(accountId).query(Long.class).list().forEach(this::eventoCancellato);
    }

    /**
     * Un admin ha sospeso chi organizza: i suoi eventi non si vedono più, e chi ci voleva andare deve saperlo.
     * Se poi l'account viene riattivato gli eventi tornano, con le stesse iscrizioni: si avvisa di nuovo.
     * Della sospensione non si parla: riguarda solo chi l'ha ricevuta.
     */
    @Transactional
    public void organizzatoreSospeso(long accountId, boolean sospeso) {
        List<Long> eventiInProgramma = db.sql("select id from evento where organizzatore_id = ? and visibile and termine >= now()")
                .param(accountId).query(Long.class).list();
        for (long eventoId : eventiInProgramma) {
            EventoBreve evento = evento(eventoId);
            String quando = QUANDO.format(evento.inizio());
            String testo = (sospeso ? "«%s» di %s non è più su FUNder: non sappiamo dirti se si farà"
                    : "«%s» di %s è di nuovo su FUNder: se eri iscritto lo sei ancora").formatted(evento.titolo(), quando);
            for (Persona p : campanellaAccesa(eventoId)) {
                notifica(p.id(), testo, sospeso ? null : "/eventi/" + eventoId);
                if (p.vuoleEmail()) {
                    email(p, (sospeso ? "Non è più su FUNder: " : "Di nuovo su FUNder: ") + evento.titolo(), sospeso ? """
                            un evento che ti interessava non è più su FUNder, e non sappiamo dirti se si farà:

                            %s
                            era previsto %s, a %s.
                            """.formatted(evento.titolo(), quando, evento.luogo()) : """
                            un evento che ti interessa è di nuovo su FUNder. Se eri iscritto, lo sei ancora.

                            %s
                            %s, a %s
                            %s/eventi/%d
                            """.formatted(evento.titolo(), quando, evento.luogo(), indirizzoSito, eventoId), null);
                }
            }
        }
    }

    // ── Messaggio di chi organizza ──

    /** Agli iscritti (anche in lista d'attesa) e a chi ha detto "Ci vado". */
    @Transactional
    public int messaggioAgliIscritti(long eventoId, String messaggio) {
        EventoBreve evento = evento(eventoId);
        List<Persona> destinatari = db.sql("""
                        select a.id, a.username, a.email, a.email_verificata from account a
                        where not a.sospeso and a.id in (
                          select account_id from iscrizione where evento_id = :evento
                          union select account_id from partecipazione where evento_id = :evento and risposta = 'SI')""")
                .param("evento", eventoId).query(this::persona).list();
        for (Persona p : destinatari) {
            notifica(p.id(), "Messaggio da %s per «%s»: %s".formatted(evento.organizzatore(), evento.titolo(), messaggio),
                    "/eventi/" + eventoId);
            if (p.vuoleEmail()) {
                email(p, "Messaggio per «" + evento.titolo() + "»", """
                        %s, che organizza «%s» (%s), ti scrive:

                        %s

                        I dettagli dell'evento: %s/eventi/%d
                        """.formatted(evento.organizzatore(), evento.titolo(), QUANDO.format(evento.inizio()), messaggio,
                        indirizzoSito, eventoId), null);
            }
        }
        return destinatari.size();
    }

    // ── Promemoria del giorno prima ──

    /**
     * Ogni mezz'ora: per gli eventi che iniziano nelle prossime 24 ore, avviso a chi ha messo il cuore
     * o ha risposto "Ci vado"/"Forse". Gli iscritti ricevono già il loro promemoria (IscrizioneService).
     */
    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT30M")
    @Transactional
    public void promemoria() {
        List<Long> daAvvisare = db.sql("""
                        select e.id from evento e join account a on a.id = e.organizzatore_id
                        where e.visibile and not a.sospeso and e.promemoria_interessati_il is null
                          and e.inizio > now() and e.inizio <= now() + interval '24 hours'""")
                .query(Long.class).list();
        for (long id : daAvvisare) {
            db.sql("update evento set promemoria_interessati_il = now() where id = ?").param(id).update();
            EventoBreve evento = evento(id);
            String giorno = oggiODomani(evento.inizio(), Instant.now());
            for (Persona p : interessati(id, "a.avvisi_promemoria")) {
                notifica(p.id(), "%s: «%s», %s".formatted(giorno, evento.titolo(), QUANDO.format(evento.inizio())),
                        "/eventi/" + id);
                if (p.vuoleEmail() && !iscritto(id, p.id())) {
                    email(p, giorno + ": " + evento.titolo(), """
                            un promemoria per un evento che ti interessa:

                            %s
                            %s, a %s
                            %s/eventi/%d
                            """.formatted(evento.titolo(), QUANDO.format(evento.inizio()), evento.luogo(),
                            indirizzoSito, id), "promemoria");
                }
            }
        }
    }

    /** Un evento delle prossime 24 ore è oggi o domani, secondo il calendario italiano. */
    static String oggiODomani(Instant inizio, Instant adesso) {
        return LocalDate.ofInstant(inizio, ROMA).equals(LocalDate.ofInstant(adesso, ROMA)) ? "Oggi" : "Domani";
    }

    // ── Il riepilogo del giovedì ──

    /** Il giovedì mattina: i 5 eventi più apprezzati del weekend, a chi non l'ha disattivato. */
    @Scheduled(cron = "0 0 9 * * THU", zone = "Europe/Rome")
    @Transactional(readOnly = true)
    public void riepilogoSettimanale() {
        LocalDate oggi = LocalDate.now(ROMA);
        Instant venerdi = oggi.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)).atStartOfDay(ROMA).toInstant();
        Instant lunedi = oggi.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay(ROMA).toInstant();
        String elenco = riepilogo(venerdi, lunedi);
        if (elenco.isEmpty()) {
            return;
        }
        List<Persona> tutti = db.sql("""
                        select id, username, email, true from account
                        where avvisi_riepilogo and email_verificata and not sospeso and registrazione_completata""")
                .query(this::persona).list();
        for (Persona p : tutti) {
            email(p, "Questo weekend su FUNder", """
                    ecco gli eventi più apprezzati di questo weekend:

                    %s
                    Tutti gli altri: %s
                    """.formatted(elenco, indirizzoSito), "riepilogo del giovedì");
        }
    }

    /** Il testo con gli eventi del riepilogo; vuoto se nel weekend non c'è niente. */
    String riepilogo(Instant dal, Instant al) {
        StringBuilder testo = new StringBuilder();
        db.sql("""
                        select e.id, e.titolo, e.inizio, e.luogo from evento e join account a on a.id = e.organizzatore_id
                        where e.visibile and not a.sospeso and e.inizio >= :dal and e.inizio < :al
                        order by (select count(*) from preferito p where p.evento_id = e.id)
                                 + (select count(*) from partecipazione p where p.evento_id = e.id and p.risposta = 'SI') desc,
                                 e.inizio
                        limit :quanti""")
                .param("dal", java.sql.Timestamp.from(dal)).param("al", java.sql.Timestamp.from(al))
                .param("quanti", EVENTI_NEL_RIEPILOGO)
                .query((r, n) -> testo.append("- %s\n  %s, a %s\n  %s/eventi/%d\n\n".formatted(r.getString(2),
                        QUANDO.format(r.getTimestamp(3).toInstant()), r.getString(4), indirizzoSito, r.getLong(1))))
                .list();
        return testo.toString();
    }

    // ── Dettagli ──

    /**
     * Chi si interessa a un evento (esclusa la persona che lo organizza): iscritti, "Ci vado"/"Forse", cuori.
     * Chi è solo in lista d'attesa no: il promemoria gli farebbe credere di avere un posto.
     * condizioneEmail: espressione SQL su "a" che dice se vuole l'email (es. a.avvisi_promemoria).
     */
    private List<Persona> interessati(long eventoId, String condizioneEmail) {
        return db.sql("""
                        select a.id, a.username, a.email, (%s) and a.email_verificata from account a
                        where not a.sospeso
                          and a.id <> (select organizzatore_id from evento where id = :evento)
                          and a.id in (select account_id from iscrizione where evento_id = :evento and not in_attesa
                                       union select account_id from partecipazione where evento_id = :evento and risposta in ('SI', 'FORSE')
                                       union select account_id from preferito where evento_id = :evento)"""
                        .formatted(condizioneEmail))
                .param("evento", eventoId).query(this::persona).list();
    }

    /** Chi va avvisato se l'evento cambia o viene cancellato: gli iscritti (sempre) e chi ha la campanella accesa. */
    private List<Persona> campanellaAccesa(long eventoId) {
        return db.sql("""
                        select a.id, a.username, a.email, a.email_verificata from account a
                        where not a.sospeso
                          and a.id <> (select organizzatore_id from evento where id = :evento)
                          and (a.id in (select account_id from iscrizione where evento_id = :evento) or %s)"""
                        .formatted(CampanellaEventoService.ACCESA))
                .param("evento", eventoId).query(this::persona).list();
    }

    private boolean iscritto(long eventoId, long accountId) {
        return db.sql("select count(*) from iscrizione where evento_id = ? and account_id = ? and not in_attesa")
                .params(eventoId, accountId).query(Long.class).single() > 0;
    }

    private EventoBreve evento(long eventoId) {
        return db.sql("""
                        select e.id, e.titolo, e.inizio, e.luogo, coalesce(a.nome, '@' || a.username)
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ?""")
                .param(eventoId)
                .query((r, n) -> new EventoBreve(r.getLong(1), r.getString(2), r.getTimestamp(3).toInstant(),
                        r.getString(4), r.getString(5)))
                .single();
    }

    private Persona persona(java.sql.ResultSet r, int n) throws java.sql.SQLException {
        return new Persona(r.getLong(1), r.getString(2), r.getString(3), r.getBoolean(4));
    }

    /** tipo: il nome dell'avviso da spegnere nelle Impostazioni (null = avviso di servizio, sempre inviato). */
    private void email(Persona p, String oggetto, String corpo, String tipo) {
        String saluto = p.username() == null ? "Ciao," : "Ciao @" + p.username() + ",";
        String piede = tipo == null ? "" : """

                ---
                Non vuoi più ricevere %s? Cambia le tue scelte qui: %s/impostazioni
                """.formatted(tipo, indirizzoSito);
        eventi.publishEvent(new EmailDaInviare(p.email(), oggetto, saluto + "\n\n" + corpo + piede));
    }

    static String taglia(String testo, int massimo) {
        return testo.length() <= massimo ? testo : testo.substring(0, massimo - 1) + "…";
    }

    /** Per i test: quanti avvisi ha una persona. */
    long conta(long accountId) {
        return db.sql("select count(*) from notifica where account_id = ?").param(accountId).query(Long.class).single();
    }
}
