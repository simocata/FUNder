package com.funder.backend.account.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "Password dimenticata": basta l'email. */
public record PasswordDimenticataRequest(
        @NotBlank(message = "Scrivi la tua email")
        @Email(message = "L'email non è valida")
        @Size(max = 254, message = "L'email è troppo lunga")
        String email) {

    public PasswordDimenticataRequest {
        email = email == null ? null : email.strip();
    }
}
