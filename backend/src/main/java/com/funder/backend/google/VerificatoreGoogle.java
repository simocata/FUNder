package com.funder.backend.google;

/** Controlla che un "biglietto" Google sia vero (firma, scadenza, destinatario). Nei test si sostituisce con uno finto. */
public interface VerificatoreGoogle {

    /** Quando FUNder non ha un ID cliente Google configurato, l'accesso con Google è spento. */
    boolean attivo();

    String clientId();

    /** Lancia ErroreApplicazione se il biglietto non è valido. */
    IdentitaGoogle verifica(String credenziale);
}
