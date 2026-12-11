package com.funder.backend.email;

/**
 * Un'email pronta da spedire. Chi la crea la "pubblica" come evento; {@link ServizioEmail}
 * la spedisce solo DOPO che il database ha salvato tutto (se il salvataggio fallisce, niente email).
 */
public record EmailDaInviare(String destinatario, String oggetto, String testo) {
}
