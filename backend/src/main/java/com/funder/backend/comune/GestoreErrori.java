package com.funder.backend.comune;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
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

    /** Foto troppo pesante: la blocca Spring prima ancora che arrivi al nostro codice. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErroreResponse> fileTroppoGrande(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ErroreResponse(
                "FOTO_TROPPO_GRANDE", "Ogni foto può pesare al massimo 5 MB", "foto"));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ErroreResponse> parteMancante(MissingServletRequestPartException e) {
        return ResponseEntity.badRequest().body(new ErroreResponse(
                "RICHIESTA_ILLEGGIBILE", "La richiesta non è scritta correttamente", e.getRequestPartName()));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ErroreResponse> tipoNonSupportato(HttpMediaTypeNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(new ErroreResponse("TIPO_NON_SUPPORTATO", "La richiesta deve essere in formato JSON"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ErroreResponse> tipoParametroSbagliato(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest().body(new ErroreResponse(
                "PARAMETRO_NON_VALIDO", "Il valore di " + e.getName() + " non è valido", e.getName()));
    }

    /** Un dato che il database non accetta (es. il carattere "zero" dentro un testo): colpa della richiesta. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErroreResponse> datoRifiutato(DataIntegrityViolationException e) {
        log.warn("Il database ha rifiutato un dato: {}", e.getMostSpecificCause().getClass().getSimpleName());
        return ResponseEntity.badRequest()
                .body(new ErroreResponse("DATI_NON_VALIDI", "Uno dei dati scritti non è accettato"));
    }

    /** Tutto il resto: un errore che non ci aspettavamo. Lo scriviamo nel log e non mostriamo dettagli. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErroreResponse> imprevisto(Exception e) throws Exception {
        // Gli errori di login e permessi non sono affare nostro: li gestisce Spring Security (401 / 403)
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
            throw e;
        }
        // Gli altri errori standard di Spring MVC (406, 400 vari, ...) portano già il loro codice HTTP:
        // sono errori di chi chiama, non nostri, quindi niente 500 e niente errore nel log
        if (e instanceof ErrorResponse erroreSpring) {
            return ResponseEntity.status(erroreSpring.getStatusCode())
                    .body(new ErroreResponse("RICHIESTA_NON_VALIDA", "La richiesta non è valida"));
        }
        log.error("Errore imprevisto", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErroreResponse("ERRORE_INTERNO", "Qualcosa è andato storto, riprova più tardi"));
    }
}
