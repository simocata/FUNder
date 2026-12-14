package com.funder.backend.comune;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Un errore "previsto" delle regole di FUNder (username già preso, link scaduto, ...).
 * Lo lancia il service; il {@link GestoreErrori} lo trasforma nella risposta JSON giusta.
 */
@Getter
public class ErroreApplicazione extends RuntimeException {

    private final HttpStatus stato;
    private final String codice;
    private final String campo;

    public ErroreApplicazione(HttpStatus stato, String codice, String messaggio, String campo) {
        super(messaggio);
        this.stato = stato;
        this.codice = codice;
        this.campo = campo;
    }

    /** 400: dati sbagliati. */
    public static ErroreApplicazione datiNonValidi(String codice, String messaggio, String campo) {
        return new ErroreApplicazione(HttpStatus.BAD_REQUEST, codice, messaggio, campo);
    }

    /** 401: non sei loggato (o le credenziali sono sbagliate). */
    public static ErroreApplicazione nonAutenticato(String codice, String messaggio) {
        return new ErroreApplicazione(HttpStatus.UNAUTHORIZED, codice, messaggio, null);
    }

    /** 429: troppe richieste ravvicinate. */
    public static ErroreApplicazione troppeRichieste(String codice, String messaggio) {
        return new ErroreApplicazione(HttpStatus.TOO_MANY_REQUESTS, codice, messaggio, null);
    }

    /** 503: un servizio esterno non risponde. */
    public static ErroreApplicazione nonDisponibile(String codice, String messaggio) {
        return new ErroreApplicazione(HttpStatus.SERVICE_UNAVAILABLE, codice, messaggio, null);
    }

    /** 404: non esiste. */
    public static ErroreApplicazione nonTrovato(String codice, String messaggio) {
        return new ErroreApplicazione(HttpStatus.NOT_FOUND, codice, messaggio, null);
    }

    /** 403: non hai il permesso. */
    public static ErroreApplicazione vietato(String codice, String messaggio) {
        return new ErroreApplicazione(HttpStatus.FORBIDDEN, codice, messaggio, null);
    }

    /** 409: conflitto con qualcosa che esiste già. */
    public static ErroreApplicazione conflitto(String codice, String messaggio, String campo) {
        return new ErroreApplicazione(HttpStatus.CONFLICT, codice, messaggio, campo);
    }
}
