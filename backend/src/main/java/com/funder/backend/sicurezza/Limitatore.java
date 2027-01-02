package com.funder.backend.sicurezza;

import com.funder.backend.comune.ErroreApplicazione;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Il "buttafuori" dei tentativi ripetuti: conta quante volte una stessa persona (indirizzo di rete, account,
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
        /** Tentativi su un account da qualunque indirizzo: ferma chi si divide su tanti computer. */
        LOGIN_OVUNQUE(20, Duration.ofMinutes(15)),
        /** Non è un limite ma un ricordo: da qui quell'account è già entrato (vedi {@link #ricorda}). */
        INDIRIZZO_NOTO(1, Duration.ofDays(30)),
        ACCOUNT_CREATI(5, Duration.ofHours(1)),
        REGISTRAZIONE_TENTATIVI(30, Duration.ofHours(1)),
        RECUPERO_EMAIL(3, Duration.ofHours(1)),
        RECUPERO_INDIRIZZO(10, Duration.ofHours(1)),
        ELIMINA_ACCOUNT(5, Duration.ofMinutes(15)),
        /** La password chiesta nelle impostazioni, per cambiare password o email. */
        PASSWORD_ATTUALE(5, Duration.ofMinutes(15)),
        CAMBIO_EMAIL(5, Duration.ofHours(1)),
        RICERCA_LUOGHI(30, Duration.ofMinutes(1)),
        SUGGERIMENTI_LUOGHI(90, Duration.ofMinutes(1)),
        VISITA_EVENTO(1, Duration.ofMinutes(30)),
        MESSAGGI_ASSISTENZA(5, Duration.ofHours(1)),
        SEGNALAZIONI(10, Duration.ofHours(1)),
        USERNAME_DISPONIBILE(120, Duration.ofMinutes(15)),
        MESSAGGI_ISCRITTI(5, Duration.ofDays(1)),
        DOMANDE(20, Duration.ofHours(1)),
        ISCRIZIONI(30, Duration.ofHours(1)),
        PUBBLICAZIONI(30, Duration.ofHours(1), "Hai pubblicato tanti eventi in poco tempo: aspetta un po' e riprova"),
        MODIFICHE_EVENTI(60, Duration.ofHours(1), "Hai fatto tante modifiche in poco tempo: aspetta un po' e riprova"),
        /** Foto profilo e copertina insieme: ridurre una foto è un lavoro pesante per il server. */
        FOTO_PROFILO(20, Duration.ofHours(1), "Hai cambiato foto tante volte in poco tempo: aspetta un po' e riprova"),
        ACCESSO_GOOGLE(60, Duration.ofMinutes(15)),
        /** Email verso la stessa casella, chiunque le chieda: finché non è confermata potrebbe essere di un estraneo. */
        EMAIL_STESSA_CASELLA(5, Duration.ofDays(1),
                "Oggi abbiamo già scritto più volte a questo indirizzo: guarda anche nello spam, oppure riprova domani");

        final int massimo;
        final Duration finestra;
        /** Cosa legge chi arriva al limite. */
        final String messaggio;

        Regola(int massimo, Duration finestra) {
            this(massimo, finestra, "Hai fatto troppi tentativi: aspetta un po' e riprova");
        }

        Regola(int massimo, Duration finestra, String messaggio) {
            this.massimo = massimo;
            this.finestra = finestra;
            this.messaggio = messaggio;
        }
    }

    /** Quante voci al massimo tiene OGNI regola, per non riempire la memoria. */
    static final int MAX_VOCI = 10_000;

    private record Finestra(Instant fine, int usati) {
    }

    /**
     * Un elenco separato per ogni regola: chi ne riempie uno (es. le visite) non fa dimenticare gli altri (es. il login).
     * Dentro ogni elenco le finestre durano tutte uguale, quindi l'ordine di arrivo è anche l'ordine di scadenza.
     */
    private final Map<Regola, LinkedHashMap<String, Finestra>> elenchi = new EnumMap<>(Regola.class);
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
        LinkedHashMap<String, Finestra> finestre = elenco(regola);
        Finestra finestra = finestre.get(chi);
        if (finestra == null || !adesso.isBefore(finestra.fine())) {
            finestre.remove(chi); // rinasce in fondo alla fila
            faiPosto(finestre, adesso);
            finestra = new Finestra(adesso.plus(regola.finestra), 0);
        }
        if (finestra.usati() >= regola.massimo) {
            throw ErroreApplicazione.troppeRichieste("TROPPI_TENTATIVI", regola.messaggio);
        }
        finestre.put(chi, new Finestra(finestra.fine(), finestra.usati() + 1));
    }

    /** Il tentativo non andava contato (es. login riuscito dallo stesso indirizzo). */
    public synchronized void restituisci(Regola regola, String chi) {
        elenco(regola).computeIfPresent(chi,
                (c, f) -> f.usati() <= 1 ? null : new Finestra(f.fine(), f.usati() - 1));
    }

    /** Riparte da zero (es. dopo un login riuscito). */
    public synchronized void azzera(Regola regola, String chi) {
        elenco(regola).remove(chi);
    }

    /** Ricorda qualcosa per la durata della regola, ripartendo da adesso. */
    public synchronized void ricorda(Regola regola, String chi) {
        azzera(regola, chi);
        consuma(regola, chi);
    }

    /** Vero se è stato ricordato e non è ancora scaduto. */
    public synchronized boolean ricordato(Regola regola, String chi) {
        Finestra finestra = elenco(regola).get(chi);
        return finestra != null && orologio.instant().isBefore(finestra.fine());
    }

    private LinkedHashMap<String, Finestra> elenco(Regola regola) {
        return elenchi.computeIfAbsent(regola, r -> new LinkedHashMap<>());
    }

    /** Toglie le voci scadute (sono le prime) e, se l'elenco è ancora pieno, solo la più vecchia. Mai tutte insieme. */
    private static void faiPosto(LinkedHashMap<String, Finestra> finestre, Instant adesso) {
        Iterator<Finestra> voci = finestre.values().iterator();
        while (voci.hasNext()) {
            boolean scaduta = !adesso.isBefore(voci.next().fine());
            if (!scaduta && finestre.size() < MAX_VOCI) {
                return;
            }
            voci.remove();
        }
    }
}
