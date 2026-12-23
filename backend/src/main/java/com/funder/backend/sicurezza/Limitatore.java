package com.funder.backend.sicurezza;

import com.funder.backend.comune.ErroreApplicazione;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Il "buttafuori" dei tentativi ripetuti: conta quante volte una stessa persona (indirizzo IP, account,
 * email) prova a fare una cosa e, oltre il limite, risponde 429 finché la finestra di tempo non finisce.
 *
 * <p>I conteggi stanno in memoria: si azzerano riavviando il backend e valgono per un solo server.
 * Online, dietro un proxy, va configurato l'indirizzo vero del visitatore (server.forward-headers-strategy),
 * altrimenti tutti sembrano arrivare dallo stesso posto.
 */
@Component
public class Limitatore {

    public enum Regola {
        LOGIN_ACCOUNT(5, Duration.ofMinutes(15)),
        LOGIN_INDIRIZZO(30, Duration.ofMinutes(15)),
        ACCOUNT_CREATI(5, Duration.ofHours(1)),
        REGISTRAZIONE_TENTATIVI(30, Duration.ofHours(1)),
        RECUPERO_EMAIL(3, Duration.ofHours(1)),
        RECUPERO_INDIRIZZO(10, Duration.ofHours(1)),
        ELIMINA_ACCOUNT(5, Duration.ofMinutes(15)),
        RICERCA_LUOGHI(30, Duration.ofMinutes(1)),
        SUGGERIMENTI_LUOGHI(90, Duration.ofMinutes(1)),
        VISITA_EVENTO(1, Duration.ofMinutes(30)),
        MESSAGGI_ASSISTENZA(5, Duration.ofHours(1)),
        SEGNALAZIONI(10, Duration.ofHours(1)),
        USERNAME_DISPONIBILE(120, Duration.ofMinutes(15)),
        MESSAGGI_ISCRITTI(5, Duration.ofDays(1)),
        DOMANDE(20, Duration.ofHours(1));

        final int massimo;
        final Duration finestra;

        Regola(int massimo, Duration finestra) {
            this.massimo = massimo;
            this.finestra = finestra;
        }
    }

    /** Oltre questo numero di voci si fa pulizia, per non riempire la memoria. */
    static final int MAX_VOCI = 10_000;

    private record Chiave(Regola regola, String chi) {
    }

    private record Finestra(Instant fine, int usati) {
    }

    private final Map<Chiave, Finestra> finestre = new HashMap<>();
    private final Clock orologio;
    private final boolean attivo;

    public Limitatore(Clock orologio, @Value("${funder.limiti.attivi:true}") boolean attivo) {
        this.orologio = orologio;
        this.attivo = attivo;
    }

    /** Segna un tentativo; se il limite è già raggiunto lancia 429 (e il tentativo non va avanti). */
    public synchronized void consuma(Regola regola, String chi) {
        if (!attivo) {
            return;
        }
        Instant adesso = orologio.instant();
        Chiave chiave = new Chiave(regola, chi);
        Finestra finestra = finestre.get(chiave);
        if (finestra == null || !adesso.isBefore(finestra.fine())) {
            faiPosto(adesso);
            finestra = new Finestra(adesso.plus(regola.finestra), 0);
        }
        if (finestra.usati() >= regola.massimo) {
            throw ErroreApplicazione.troppeRichieste("TROPPI_TENTATIVI",
                    "Hai fatto troppi tentativi: aspetta un po' e riprova");
        }
        finestre.put(chiave, new Finestra(finestra.fine(), finestra.usati() + 1));
    }

    /** Il tentativo non andava contato (es. login riuscito dallo stesso indirizzo). */
    public synchronized void restituisci(Regola regola, String chi) {
        finestre.computeIfPresent(new Chiave(regola, chi),
                (c, f) -> f.usati() <= 1 ? null : new Finestra(f.fine(), f.usati() - 1));
    }

    /** Riparte da zero (es. dopo un login riuscito). */
    public synchronized void azzera(Regola regola, String chi) {
        finestre.remove(new Chiave(regola, chi));
    }

    private void faiPosto(Instant adesso) {
        if (finestre.size() < MAX_VOCI) {
            return;
        }
        finestre.values().removeIf(f -> !adesso.isBefore(f.fine()));
        if (finestre.size() >= MAX_VOCI) {
            finestre.clear(); // caso estremo: meglio dimenticare i conteggi che finire la memoria
        }
    }
}
