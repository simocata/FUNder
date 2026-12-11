package com.funder.backend.comune;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Lo "sportello reclami": qualsiasi errore succeda in un controller arriva qui
 * e viene trasformato nel formato unico {@link ErroreResponse}.
 */
@Slf4j
@RestControllerAdvice
public class GestoreErrori {

    /** Errori delle regole di FUNder, lanciati dai service. */
    @ExceptionHandler(ErroreApplicazione.class)
    ResponseEntity<ErroreResponse> erroreApplicazione(ErroreApplicazione e) {
        return ResponseEntity.status(e.getStato())
                .body(new ErroreResponse(e.getCodice(), e.getMessage(), e.getCampo()));
    }

    /** Un campo del modulo non rispetta le regole (@NotBlank, @Email, @Size, ...). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErroreResponse> datiNonValidi(MethodArgumentNotValidException e) {
        FieldError primo = e.getBindingResult().getFieldError();
        String campo = primo != null ? primo.getField() : null;
        String messaggio = primo != null ? primo.getDefaultMessage() : "Dati non validi";
        return ResponseEntity.badRequest().body(new ErroreResponse("DATI_NON_VALIDI", messaggio, campo));
    }

    /** Il corpo della richiesta non è un JSON leggibile (o una data scritta male). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErroreResponse> jsonIllegibile(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(new ErroreResponse("RICHIESTA_ILLEGGIBILE", "La richiesta non è scritta correttamente"));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ErroreResponse> parametroMancante(MissingServletRequestParameterException e) {
        return ResponseEntity.badRequest().body(new ErroreResponse(
                "PARAMETRO_MANCANTE", "Manca il parametro " + e.getParameterName(), e.getParameterName()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErroreResponse> nonTrovato(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErroreResponse("NON_TROVATO", "Questo indirizzo non esiste"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ErroreResponse> metodoNonSupportato(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(new ErroreResponse("METODO_NON_SUPPORTATO", "Operazione non permessa su questo indirizzo"));
    }

    /** Tutto il resto: un errore che non ci aspettavamo. Lo scriviamo nel log e non mostriamo dettagli. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErroreResponse> imprevisto(Exception e) {
        log.error("Errore imprevisto", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErroreResponse("ERRORE_INTERNO", "Qualcosa è andato storto, riprova più tardi"));
    }
}
