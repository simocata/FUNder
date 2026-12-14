package com.funder.backend.account.dto;

import jakarta.validation.constraints.NotBlank;

/** Il codice preso dal link dell'email (?token=...). */
public record VerificaEmailRequest(@NotBlank(message = "Manca il codice del link") String token) {
}
