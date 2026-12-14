package com.funder.backend.account.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** Chi è entrato con Google finisce la registrazione: username, data di nascita e termini. */
public record CompletaRegistrazioneRequest(
        @NotBlank(message = "Scegli uno username")
        String username,

        @NotNull(message = "Scrivi la tua data di nascita")
        LocalDate dataNascita,

        @AssertTrue(message = "Devi accettare i termini d'uso e l'informativa privacy")
        boolean accettoTermini) {

    public CompletaRegistrazioneRequest {
        username = username == null ? null : username.strip();
    }
}
