package com.funder.backend.iscrizione;

import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.email.EmailDaInviare;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Iscrizione a un evento tramite il sito: posti massimi (facoltativi), lista d'attesa, email di conferma,
 * promemoria il giorno prima e riepilogo per chi organizza.
 */
@Service
@RequiredArgsConstructor
public class IscrizioneService {

    static final int MAX_PERSONE = 10;
    private static final ZoneId ROMA = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("EEEE d MMMM 'alle' HH:mm", Locale.ITALIAN).withZone(ROMA);
    private static final DateTimeFormatter QUANDO_BREVE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ROMA);

    private final JdbcClient db;
    private final com.funder.backend.avvisi.AvvisiService avvisi;
    private final ApplicationEventPublisher eventi;

    @Value("${funder.sito.indirizzo}")
    private String indirizzoSito;

    public record Iscritto(String username, String nome, String email, int persone, boolean inAttesa, Instant creatoIl,
                           boolean presente) {
    }

    public record Mia(int persone, boolean inAttesa, int posizione) {
    }

    /** "iscritti" solo per chi organizza e per l'admin, altrimenti null. */
    public record Situazione(boolean attiva, Integer postiMassimi, long occupati, long inAttesa, Mia mia,
                             List<Iscritto> iscritti) {
    }

    private record Evento(long id, String titolo, Instant inizio, String luogo, String indirizzo, long organizzatoreId,
                          String emailOrganizzatore, boolean visibile, boolean sospeso, boolean attiva,
                          Integer postiMassimi, boolean finito) {
    }

    // ── Lettura ──

    @Transactional(readOnly = true)
    public Situazione situazione(long eventoId, Long chi, boolean admin) {
        Evento evento = trova(eventoId, chi, admin, false);
        long occupati = db.sql("select coalesce(sum(persone), 0) from iscrizione where evento_id = ? and not in_attesa")
                .param(eventoId).query(Long.class).single();
        long inAttesa = db.sql("select count(*) from iscrizione where evento_id = ? and in_attesa")
                .param(eventoId).query(Long.class).single();
        Mia mia = chi == null ? null : db.sql("""
                        select persone, in_attesa,
                               case when in_attesa then (select count(*) from iscrizione x where x.evento_id = i.evento_id
                                                         and x.in_attesa and x.creato_il <= i.creato_il) else 0 end
                        from iscrizione i where evento_id = ? and account_id = ?""")
                .params(eventoId, chi)
                .query((r, n) -> new Mia(r.getInt(1), r.getBoolean(2), r.getInt(3))).optional().orElse(null);
        boolean vede = admin || (chi != null && chi == evento.organizzatoreId());
        return new Situazione(evento.attiva(), evento.postiMassimi(), occupati, inAttesa, mia,
                vede ? elenco(eventoId) : null);
    }

    /** Per il file CSV: solo chi organizza l'evento (o l'admin). */
    @Transactional(readOnly = true)
    public List<Iscritto> elencoPerChiOrganizza(long eventoId, long chi, boolean admin) {
        Evento evento = trova(eventoId, chi, admin, false);
        if (!admin && chi != evento.organizzatoreId()) {
            throw ErroreApplicazione.vietato("NON_TUO", "Solo chi organizza l'evento vede gli iscritti");
        }
        return elenco(eventoId);
    }

    private List<Iscritto> elenco(long eventoId) {
        return db.sql("""
                        select a.username, a.nome, a.email, i.persone, i.in_attesa, i.creato_il, i.presente
                        from iscrizione i join account a on a.id = i.account_id
                        where i.evento_id = ? order by i.in_attesa, i.creato_il""")
                .param(eventoId)
                .query((r, n) -> new Iscritto(r.getString(1), r.getString(2), r.getString(3), r.getInt(4),
                        r.getBoolean(5), r.getObject(6, OffsetDateTime.class).toInstant(), r.getBoolean(7)))
                .list();
    }

    /** Check-in all'ingresso: chi organizza spunta chi è arrivato (o toglie la spunta). */
    @Transactional
    public void segnaPresente(long eventoId, String username, boolean presente, long chi, boolean admin) {
        Evento evento = trova(eventoId, chi, admin, false);
        if (!admin && chi != evento.organizzatoreId()) {
            throw ErroreApplicazione.vietato("NON_TUO", "Solo chi organizza l'evento fa il check-in");
        }
        int cambiate = db.sql("""
                        update iscrizione set presente = ? where evento_id = ? and not in_attesa
                          and account_id = (select id from account where username = ?)""")
                .params(presente, eventoId, username).update();
        if (cambiate == 0) {
            throw ErroreApplicazione.nonTrovato("ISCRIZIONE_NON_TROVATA", "Questa persona non è iscritta all'evento");
        }
    }

    // ── Iscriversi e disdire ──

    @Transactional
    public void iscrivi(long eventoId, long chi, int persone) {
        if (persone < 1 || persone > MAX_PERSONE) {
            throw ErroreApplicazione.datiNonValidi("PERSONE_NON_VALIDE", "Le persone possono essere da 1 a " + MAX_PERSONE, "persone");
        }
        Evento evento = trovaPerIscriversi(eventoId, chi);
        Integer posti = evento.postiMassimi();
        if (posti != null && persone > posti) { // non ci starebbero mai, nemmeno aspettando
            throw ErroreApplicazione.datiNonValidi("PERSONE_TROPPE", posti == 1
                    ? "C'è un posto solo in tutto: puoi iscrivere una persona"
                    : "I posti in tutto sono %d: puoi iscrivere al massimo %d persone".formatted(posti, posti), "persone");
        }
        Boolean esistente = db.sql("select in_attesa from iscrizione where evento_id = ? and account_id = ?")
                .params(eventoId, chi).query(Boolean.class).optional().orElse(null);

        if (esistente == null) {
            if (chi == evento.organizzatoreId()) {
                throw ErroreApplicazione.conflitto("EVENTO_TUO", "È un tuo evento: non serve iscriverti, e il posto resta per gli altri", null);
            }
            controllaEmailConfermata(chi);
            // Prima chi aspetta già e ora ci sta. Chi resta in attesa chiede più posti di quelli liberi:
            // non deve fermare chi arriva dopo e ne chiede meno (è la stessa regola di promuovi)
            promuovi(eventoId);
            long liberi = posti == null ? Long.MAX_VALUE : Math.max(posti - occupati(eventoId), 0);
            boolean sta = persone <= liberi;
            db.sql("insert into iscrizione (account_id, evento_id, persone, in_attesa) values (?, ?, ?, ?)")
                    .params(chi, eventoId, persone, !sta).update();
            email(chi, sta ? "Sei iscritto: " + evento.titolo() : "Sei in lista d'attesa: " + evento.titolo(), evento,
                    sta ? "ti sei iscritto per %s.".formatted(quante(persone))
                            : liberi == 0
                            ? "i posti sono finiti: sei in lista d'attesa per %s. Se si libera un posto ti scriviamo.".formatted(quante(persone))
                            : ("%s e tu ne hai chiesti %d: sei in lista d'attesa, ti scriviamo appena si liberano. "
                                    + "Se ti basta meno, cambia il numero di persone dalla pagina dell'evento e sei dentro subito.")
                                    .formatted(liberi == 1 ? "resta un posto solo" : "restano %d posti".formatted(liberi), persone));
            return;
        }
        // Già iscritto: si cambia il numero di persone. Se non ci stanno più, si resta come si era.
        if (!esistente) {
            long attuali = db.sql("select persone from iscrizione where evento_id = ? and account_id = ?")
                    .params(eventoId, chi).query(Long.class).single();
            if (posti != null && occupati(eventoId) - attuali + persone > posti) {
                throw ErroreApplicazione.conflitto("POSTI_FINITI", "Non ci sono abbastanza posti per tutte queste persone", "persone");
            }
        }
        db.sql("update iscrizione set persone = ? where evento_id = ? and account_id = ?").params(persone, eventoId, chi).update();
        promuovi(eventoId);
    }

    @Transactional
    public void disdici(long eventoId, long chi) {
        if (trova(eventoId, chi, false, true).finito()) {
            throw ErroreApplicazione.conflitto("EVENTO_FINITO", "L'evento è già finito: non serve più disdire", null);
        }
        int tolte = db.sql("delete from iscrizione where evento_id = ? and account_id = ?").params(eventoId, chi).update();
        if (tolte > 0) {
            promuovi(eventoId);
        }
    }

    /**
     * Fa salire dalla lista d'attesa chi ora ci sta (in ordine di arrivo) e lo avvisa.
     * A evento finito non succede niente: dire "si è liberato un posto" sarebbe solo un avviso sbagliato.
     */
    @Transactional
    public void promuovi(long eventoId) {
        Evento evento = trova(eventoId, null, true, true);
        if (!evento.attiva() || evento.finito()) {
            return;
        }
        Integer posti = evento.postiMassimi();
        long occupati = occupati(eventoId);
        record InAttesa(long account, int persone) {
        }
        List<InAttesa> coda = db.sql("select account_id, persone from iscrizione where evento_id = ? and in_attesa order by creato_il")
                .param(eventoId).query((r, n) -> new InAttesa(r.getLong(1), r.getInt(2))).list();
        for (InAttesa chi : coda) {
            if (posti != null && occupati + chi.persone() > posti) {
                continue; // non ci sta: si prova con il prossimo
            }
            occupati += chi.persone();
            db.sql("update iscrizione set in_attesa = false where evento_id = ? and account_id = ?").params(eventoId, chi.account()).update();
            avvisi.notifica(chi.account(), "Si è liberato un posto: ora sei iscritto a «%s»".formatted(evento.titolo()),
                    "/eventi/" + eventoId);
            email(chi.account(), "Si è liberato un posto: " + evento.titolo(), evento,
                    "si è liberato un posto: ora sei iscritto per %s.".formatted(quante(chi.persone())));
        }
    }

    /**
     * Gli eventi di altri dove questa persona è iscritta. Da chiamare PRIMA di eliminare il suo account:
     * dopo, promuovi() su ognuno dà il posto a chi aspettava. Li blocca (sempre nello stesso ordine) finché non si è finito.
     */
    @Transactional
    public List<Long> bloccaEventiDi(long accountId) {
        return db.sql("""
                        select id from evento
                        where organizzatore_id <> :io and id in (select evento_id from iscrizione where account_id = :io)
                        order by id for update""")
                .param("io", accountId).query(Long.class).list();
    }

    /** Chi organizza non può scendere sotto le persone già iscritte: qualcuno resterebbe fuori senza saperlo. */
    @Transactional
    public void controllaNuoviPosti(long eventoId, Integer nuovi) {
        Evento evento = trova(eventoId, null, true, true);
        boolean diminuiscono = nuovi != null && (evento.postiMassimi() == null || nuovi < evento.postiMassimi());
        long occupati = occupati(eventoId);
        if (diminuiscono && nuovi < occupati) {
            throw ErroreApplicazione.datiNonValidi("POSTI_TROPPO_POCHI",
                    "Ci sono già %d persone iscritte: i posti non possono essere meno di %d".formatted(occupati, occupati),
                    "postiMassimi");
        }
    }

    /**
     * Chi organizza non vuole più le iscrizioni. Se qualcuno si è già iscritto serve la sua conferma:
     * le iscrizioni si cancellano (altrimenti conterebbero ancora tra chi ci va) e ognuno viene avvisato.
     */
    @Transactional
    public void chiudi(long eventoId, boolean confermato) {
        Evento evento = trova(eventoId, null, true, true);
        List<Long> iscritti = db.sql("select account_id from iscrizione where evento_id = ?").param(eventoId).query(Long.class).list();
        if (iscritti.isEmpty()) {
            return;
        }
        if (evento.finito()) {
            throw ErroreApplicazione.datiNonValidi("EVENTO_FINITO",
                    "L'evento è finito e aveva degli iscritti: l'iscrizione non si può più togliere", "iscrizione");
        }
        if (!confermato) {
            throw ErroreApplicazione.conflitto("CI_SONO_ISCRITTI", iscritti.size() == 1
                    ? "C'è già un'iscrizione: togliendo l'iscrizione dal sito viene cancellata, e la persona riceve un avviso"
                    : "Ci sono già %d iscrizioni: togliendo l'iscrizione dal sito vengono cancellate, e ogni persona riceve un avviso"
                            .formatted(iscritti.size()), "iscrizione");
        }
        db.sql("delete from iscrizione where evento_id = ?").param(eventoId).update();
        for (long chi : iscritti) {
            avvisi.notifica(chi, "Per «%s» non serve più iscriversi: la tua iscrizione è stata tolta".formatted(evento.titolo()),
                    "/eventi/" + eventoId);
            email(chi, "Iscrizione tolta: " + evento.titolo(), evento,
                    "chi organizza ha tolto le iscrizioni dal sito, quindi la tua non vale più. L'evento resta in programma: "
                            + "guarda la pagina per sapere come partecipare.", false);
        }
    }

    // ── Promemoria e riepilogo ──

    /** Ogni mezz'ora: agli eventi che iniziano nelle prossime 24 ore, promemoria agli iscritti e riepilogo a chi organizza. */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT30M")
    @Transactional
    public void inviaPromemoria() {
        List<Long> daAvvisare = db.sql("""
                        select e.id from evento e join account a on a.id = e.organizzatore_id
                        where e.iscrizioni_aperte and e.visibile and not a.sospeso and e.promemoria_inviato_il is null
                          and e.inizio > now() and e.inizio <= now() + interval '24 hours'""")
                .query(Long.class).list();
        for (long id : daAvvisare) {
            db.sql("update evento set promemoria_inviato_il = now() where id = ?").param(id).update();
            Evento evento = trova(id, null, true, false);
            List<Iscritto> tutti = elenco(id);
            List<Iscritto> confermati = tutti.stream().filter(i -> !i.inAttesa()).toList();
            Set<String> loVogliono = chiVuoleIlPromemoria(id);
            for (Iscritto iscritto : confermati) {
                if (!loVogliono.contains(iscritto.username())) {
                    continue;
                }
                eventi.publishEvent(new EmailDaInviare(iscritto.email(), "Promemoria: " + evento.titolo(), """
                        Ciao @%s,

                        un promemoria: %s è %s, a %s (%s).
                        Sei iscritto per %d %s.

                        I dettagli: %s

                        Se non puoi più venire, disdici dalla pagina dell'evento: libererai il posto per qualcun altro.

                        ---
                        Non vuoi più ricevere promemoria? Cambia le tue scelte qui: %s/impostazioni
                        """.formatted(iscritto.username(), evento.titolo(), QUANDO.format(evento.inizio()), evento.luogo(),
                        evento.indirizzo(), iscritto.persone(), iscritto.persone() == 1 ? "persona" : "persone",
                        link(evento), indirizzoSito)));
            }
            long persone = confermati.stream().mapToLong(Iscritto::persone).sum();
            long attesa = tutti.size() - confermati.size();
            StringBuilder righe = new StringBuilder();
            confermati.forEach(i -> righe.append("- %s (@%s): %d\n".formatted(i.nome() == null ? i.username() : i.nome(), i.username(), i.persone())));
            eventi.publishEvent(new EmailDaInviare(evento.emailOrganizzatore(), "Riepilogo iscritti: " + evento.titolo(), """
                    Ciao,

                    ecco il riepilogo degli iscritti a «%s» (%s, %s):

                    Iscritti: %d (%d persone in tutto)%s
                    In lista d'attesa: %d

                    %s
                    Puoi scaricare l'elenco completo, con le email, dalla pagina «I miei eventi» del sito: %s/i-miei-eventi
                    """.formatted(evento.titolo(), QUANDO.format(evento.inizio()), evento.luogo(), confermati.size(), persone,
                    evento.postiMassimi() == null ? "" : ", su " + evento.postiMassimi() + " posti", attesa,
                    righe.length() == 0 ? "Nessuno si è iscritto.\n" : "Iscritti:\n" + righe, indirizzoSito)));
        }
    }

    /** Gli iscritti che ricevono l'email: chi ha spento i promemoria nelle Impostazioni ha solo l'avviso sul sito. */
    private Set<String> chiVuoleIlPromemoria(long eventoId) {
        return new HashSet<>(db.sql("""
                        select a.username from iscrizione i join account a on a.id = i.account_id
                        where i.evento_id = ? and a.avvisi_promemoria and a.email_verificata and not a.sospeso""")
                .param(eventoId).query(String.class).list());
    }

    // ── Dettagli ──

    private static String quante(int persone) {
        return persone + (persone == 1 ? " persona" : " persone");
    }

    private long occupati(long eventoId) {
        return db.sql("select coalesce(sum(persone), 0) from iscrizione where evento_id = ? and not in_attesa")
                .param(eventoId).query(Long.class).single();
    }

    private String link(Evento evento) {
        return indirizzoSito + "/eventi/" + evento.id();
    }

    private void email(long accountId, String oggetto, Evento evento, String frase) {
        email(accountId, oggetto, evento, frase, true);
    }

    private void email(long accountId, String oggetto, Evento evento, String frase, boolean siPuoDisdire) {
        db.sql("select username, email from account where id = ? and email_verificata").param(accountId)
                .query((r, n) -> new String[] {r.getString(1), r.getString(2)}).optional().ifPresent(a ->
                        eventi.publishEvent(new EmailDaInviare(a[1], oggetto, """
                                Ciao @%s,

                                %s

                                %s
                                %s, a %s (%s)
                                I dettagli: %s
                                %s""".formatted(a[0], frase, evento.titolo(), QUANDO.format(evento.inizio()), evento.luogo(),
                                evento.indirizzo(), link(evento),
                                siPuoDisdire ? "\nPer disdire apri la pagina dell'evento e premi «Disdici».\n" : ""))));
    }

    static String quandoBreve(Instant istante) {
        return QUANDO_BREVE.format(istante);
    }

    private Evento trovaPerIscriversi(long eventoId, long chi) {
        Evento evento = trova(eventoId, chi, false, true);
        if (!evento.attiva()) {
            throw ErroreApplicazione.conflitto("ISCRIZIONI_NON_APERTE", "Per questo evento non ci si iscrive dal sito", null);
        }
        if (evento.finito()) {
            throw ErroreApplicazione.conflitto("EVENTO_FINITO", "L'evento è già finito", null);
        }
        return evento;
    }

    /**
     * Come per pubblicare: senza conferma, chiunque potrebbe registrarsi con l'indirizzo di un altro
     * e fargli arrivare le nostre email (e a chi organizza arriverebbe un contatto falso).
     */
    private void controllaEmailConfermata(long chi) {
        boolean confermata = db.sql("select email_verificata from account where id = ?").param(chi)
                .query(Boolean.class).optional().orElse(false);
        if (!confermata) {
            throw ErroreApplicazione.vietato("EMAIL_NON_VERIFICATA", "Conferma la tua email prima di iscriverti");
        }
    }

    /** Si vede solo ciò che è pubblico (o, per chi lo organizza e per l'admin, anche il resto). "blocca" ferma gli altri mentre si contano i posti. */
    private Evento trova(long eventoId, Long chi, boolean admin, boolean blocca) {
        Evento evento = db.sql("""
                        select e.id, e.titolo, e.inizio, e.luogo, e.indirizzo, e.organizzatore_id, a.email, e.visibile,
                               a.sospeso, e.iscrizioni_aperte, e.posti_massimi, e.termine < now()
                        from evento e join account a on a.id = e.organizzatore_id where e.id = ? %s"""
                        .formatted(blocca ? "for update of e" : ""))
                .param(eventoId)
                .query((r, n) -> new Evento(r.getLong(1), r.getString(2), r.getObject(3, OffsetDateTime.class).toInstant(),
                        r.getString(4), r.getString(5), r.getLong(6), r.getString(7), r.getBoolean(8), r.getBoolean(9),
                        r.getBoolean(10), (Integer) r.getObject(11), r.getBoolean(12)))
                .optional()
                .orElseThrow(IscrizioneService::nonTrovato);
        boolean pubblico = evento.visibile() && !evento.sospeso();
        if (!pubblico && !admin && (chi == null || chi != evento.organizzatoreId())) {
            throw nonTrovato();
        }
        return evento;
    }

    private static ErroreApplicazione nonTrovato() {
        return ErroreApplicazione.nonTrovato("EVENTO_NON_TROVATO", "Questo evento non esiste");
    }
}
