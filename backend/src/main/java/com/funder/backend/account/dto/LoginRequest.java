package com.funder.backend.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Il foglietto del login: email OPPURE username, più la password. */
public record LoginRequest(
        @NotBlank(message = "Scrivi la tua email o il tuo username")
        @Size(max = 254, message = "Email o username troppo lungo")
        String identificativo,

        @NotBlank(message = "Scrivi la password")
        @Size(max = 200, message = "Password troppo lunga")
        String password) {
}
