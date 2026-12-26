package com.funder.backend.account.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** «Cambia email» dalle impostazioni. */
public record CambiaEmailRequest(
        @NotBlank(message = "Scrivi la nuova email")
        @Email(message = "L'email non è valida")
        @Size(max = 254, message = "L'email è troppo lunga")
        String nuovaEmail,

        @NotBlank(message = "Scrivi la password che usi adesso")
        @Size(max = 200, message = "La password non è corretta")
        String passwordAttuale) {

    /** Le tastiere dei telefoni aggiungono spesso uno spazio dopo l'email. */
    public CambiaEmailRequest {
        nuovaEmail = nuovaEmail == null ? null : nuovaEmail.strip();
    }
}
