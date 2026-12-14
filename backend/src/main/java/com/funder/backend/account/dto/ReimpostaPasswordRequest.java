package com.funder.backend.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Il codice preso dal link dell'email più la nuova password. */
public record ReimpostaPasswordRequest(
        @NotBlank(message = "Manca il codice del link")
        String token,

        @NotBlank(message = "Scegli una nuova password")
        @Size(min = 8, max = 72, message = "La password deve avere da 8 a 72 caratteri")
        String nuovaPassword) {
}
