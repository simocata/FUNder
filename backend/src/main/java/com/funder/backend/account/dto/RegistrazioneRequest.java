package com.funder.backend.account.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Il "foglietto" della registrazione: solo questi campi possono entrare.
 * I controlli più complessi (età, username riservati, ...) li fa AccountService.
 */
public record RegistrazioneRequest(
        @NotBlank(message = "Scrivi la tua email")
        @Email(message = "L'email non è valida")
        @Size(max = 254, message = "L'email è troppo lunga")
        String email,

        // BCrypt usa al massimo 72 caratteri
        @NotBlank(message = "Scegli una password")
        @Size(min = 8, max = 72, message = "La password deve avere da 8 a 72 caratteri")
        String password,

        @NotBlank(message = "Scegli uno username")
        String username,

        @NotNull(message = "Scrivi la tua data di nascita")
        LocalDate dataNascita,

        @AssertTrue(message = "Devi accettare i termini d'uso e l'informativa privacy")
        boolean accettoTermini) {

    /** Toglie gli spazi ai lati dell'email e dello username (capita copiando e incollando). */
    public RegistrazioneRequest {
        email = email == null ? null : email.strip();
        username = username == null ? null : username.strip();
    }
}
