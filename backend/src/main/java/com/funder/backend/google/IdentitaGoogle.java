package com.funder.backend.google;

/** Ciò che Google ci garantisce su una persona, dopo aver controllato il suo "biglietto" (token ID). */
public record IdentitaGoogle(String codice, String email, boolean emailVerificata, String nome) {
}
