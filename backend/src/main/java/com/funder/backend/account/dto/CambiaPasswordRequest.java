package com.funder.backend.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** «Cambia password» dalle impostazioni. */
public record CambiaPasswordRequest(
        @NotBlank(message = "Scrivi la password che usi adesso")
        @Size(max = 200, message = "La password non è corretta")
        String passwordAttuale,

        @NotBlank(message = "Scegli una nuova password")
        @Size(min = 8, max = 72, message = "La password deve avere da 8 a 72 caratteri")
        String nuovaPassword) {
}
