package com.funder.backend.avvisi;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gli avvisi che partirebbero a raffica: qui aspettano qualche minuto e si riuniscono.
 * <ul>
 *   <li>chi pubblica cinque eventi di fila manda un avviso solo a chi lo segue, e se ne cancella uno subito non si nota;</li>
 *   <li>chi corregge tre volte lo stesso evento manda un avviso solo, con quello che è cambiato davvero
 *       (niente, se alla fine è tornato com'era).</li>
 * </ul>
 * Poi lo stesso profilo, o lo stesso evento, non manda un altro avviso per un po'. Chi ci va tra poche ore fa eccezione:
 * deve saperlo in fretta.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvvisiInAttesa {

    /** Sotto questo tempo dall'inizio un cambiamento è urgente. */
    private static final String MANCA_POCO = "interval '3 hours'";

    private final JdbcClient db;
    private final AvvisiService avvisi;
    private final TransactionTemplate transazione;

    /** Quanto si aspetta dopo l'ultima modifica (o pubblicazione): online 10 minuti. Gli altri tempi dipendono da questo. */
    @Value("${funder.avvisi.attesa}")
    private Duration attesa;

    private record Dati(Instant inizio, String luogo, String indirizzo, BigDecimal prezzo) {
    }

    // ── Cosa si mette in attesa ──

    /** Un evento appena pubblicato (per le ripetizioni: solo il primo). */
    @Transactional
    public void nuovoEvento(long eventoId) {
        db.sql("update evento set da_annunciare_dal = now() where id = ?").param(eventoId).update();
    }

    /** Da chiamare PRIMA di salvare una modifica: tiene da parte com'era l'evento, se non l'ha già fatto un'altra poco fa. */
    @Transactional
    public void staPerCambiare(long eventoId) {
        db.sql("""
                        insert into evento_cambiato (evento_id, inizio, luogo, indirizzo, prezzo)
                        select id, inizio, luogo, indirizzo, prezzo from evento where id = ? for no key update
                        on conflict (evento_id) do update set ultimo_il = now()""").param(eventoId).update();
    }

    // ── Quando partono ──

    /** Ogni minuto: manda gli avvisi che hanno aspettato abbastanza. Uno che non riesce non ferma gli altri. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
    public void manda() {
        organizzatoriPronti().forEach(id -> prova(() -> annunciaNuovi(id)));
        cambiatiPronti().forEach(id -> prova(() -> raccontaCambiamento(id)));
    }

    private void prova(Runnable avviso) {
        try {
            transazione.executeWithoutResult(t -> avviso.run());
        } catch (RuntimeException e) {
            log.error("Un avviso in attesa non è partito: si riprova tra un minuto", e);
        }
    }

    /** Chi ha eventi da annunciare, non ne pubblica altri da un po' e non ha appena mandato un annuncio. */
    private List<Long> organizzatoriPronti() {
        return db.sql("""
                        select e.organizzatore_id from evento e join account a on a.id = e.organizzatore_id
                        where e.da_annunciare_dal is not null and e.visibile and not a.sospeso and e.termine > now()
                          and (a.ultimo_annuncio_il is null or a.ultimo_annuncio_il <= now() - :pausa * interval '1 second')
                        group by e.organizzatore_id
                        having max(e.da_annunciare_dal) <= now() - :attesa * interval '1 second'
                            or min(e.da_annunciare_dal) <= now() - :massimo * interval '1 second'""")
                .param("attesa", attesa.toSeconds()).param("massimo", massimo().toSeconds()).param("pausa", pausa().toSeconds())
                .query(Long.class).list();
    }

    private void annunciaNuovi(long organizzatoreId) {
        // Prima l'account e poi gli eventi: lo stesso ordine di chi pubblica o si cancella
        db.sql("update account set ultimo_annuncio_il = now() where id = ?").param(organizzatoreId).update();
        List<Long> nuovi = db.sql("""
                        with annunciati as (
                          update evento set da_annunciare_dal = null
                          where organizzatore_id = ? and da_annunciare_dal is not null and visibile
                          returning id, inizio, termine)
                        select id from annunciati where termine > now() order by inizio, id""")
                .param(organizzatoreId).query(Long.class).list();
        if (!nuovi.isEmpty()) {
            avvisi.nuoviEventi(organizzatoreId, nuovi);
        }
    }

    /** Gli eventi modificati da un po' (pochissimo, se iniziano a breve: con la data di prima o con quella nuova). */
    private List<Long> cambiatiPronti() {
        return db.sql("""
                        select evento_id from (
                          select c.evento_id, c.primo_il, c.ultimo_il, e.cambiamento_avvisato_il,
                                 least(c.inizio, e.inizio) <= now() + %s as urgente
                          from evento_cambiato c join evento e on e.id = c.evento_id
                          join account a on a.id = e.organizzatore_id
                          where e.visibile and not a.sospeso) in_attesa
                        where (urgente and (ultimo_il <= now() - :poco * interval '1 second'
                                            or primo_il <= now() - :attesa * interval '1 second'))
                           or ((ultimo_il <= now() - :attesa * interval '1 second'
                                or primo_il <= now() - :massimo * interval '1 second')
                               and (cambiamento_avvisato_il is null
                                    or cambiamento_avvisato_il <= now() - :pausa * interval '1 second'))""".formatted(MANCA_POCO))
                .param("poco", attesa.toSeconds() / 5).param("attesa", attesa.toSeconds())
                .param("massimo", massimo().toSeconds()).param("pausa", pausa().toSeconds())
                .query(Long.class).list();
    }

    private void raccontaCambiamento(long eventoId) {
        // Prima si ferma l'evento: se chi organizza lo sta salvando proprio ora, si legge com'è dopo
        boolean finito = db.sql("select termine <= now() from evento where id = ? for no key update")
                .param(eventoId).query(Boolean.class).optional().orElse(true);
        Dati prima = db.sql("delete from evento_cambiato where evento_id = ? returning inizio, luogo, indirizzo, prezzo")
                .param(eventoId).query(AvvisiInAttesa::dati).optional().orElse(null);
        if (finito || prima == null) {
            return; // a evento finito non interessa più a nessuno
        }
        Dati adesso = db.sql("select inizio, luogo, indirizzo, prezzo from evento where id = ?")
                .param(eventoId).query(AvvisiInAttesa::dati).single();
        String cosaCambia = differenza(prima, adesso);
        if (cosaCambia != null) {
            db.sql("update evento set cambiamento_avvisato_il = now() where id = ?").param(eventoId).update();
            avvisi.eventoCambiato(eventoId, cosaCambia);
        }
    }

    /** Anche se qualcuno continua a modificare, prima o poi l'avviso parte: online dopo mezz'ora. */
    private Duration massimo() {
        return attesa.multipliedBy(3);
    }

    /** Quanto passa almeno tra due avvisi dello stesso profilo, o dello stesso evento: online un'ora. */
    private Duration pausa() {
        return attesa.multipliedBy(6);
    }

    // ── Cosa è cambiato ──

    /** Cosa cambia per chi ci va (data, ora, luogo o prezzo); null se niente di importante. */
    private static String differenza(Dati prima, Dati adesso) {
        List<String> cose = new ArrayList<>();
        // Il sito manda ore e minuti: i secondi, se ci sono, non contano come un cambiamento
        if (!adesso.inizio().truncatedTo(ChronoUnit.MINUTES).equals(prima.inizio().truncatedTo(ChronoUnit.MINUTES))) {
            cose.add("ora " + AvvisiService.QUANDO.format(adesso.inizio()));
        }
        if (!adesso.luogo().equals(prima.luogo()) || !adesso.indirizzo().equals(prima.indirizzo())) {
            cose.add("ora è a " + adesso.luogo() + " (" + adesso.indirizzo() + ")");
        }
        if (adesso.prezzo().compareTo(prima.prezzo()) != 0) { // 10 e 10.00 sono lo stesso prezzo
            boolean gratis = adesso.prezzo().signum() == 0;
            boolean eraGratis = prima.prezzo().signum() == 0;
            cose.add((gratis ? "ora è gratis" : "ora costa " + euro(adesso.prezzo()))
                    + (eraGratis ? " (prima era gratis)" : " (prima " + euro(prima.prezzo()) + ")"));
        }
        return cose.isEmpty() ? null : String.join(", ", cose);
    }

    /** 12.5 → "12,50 €" */
    private static String euro(BigDecimal prezzo) {
        return NumberFormat.getCurrencyInstance(Locale.ITALY).format(prezzo);
    }

    private static Dati dati(ResultSet r, int n) throws SQLException {
        return new Dati(r.getTimestamp(1).toInstant(), r.getString(2), r.getString(3), r.getBigDecimal(4));
    }
}
