package com.funder.backend.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Per creare una categoria basta il nome (l'indirizzo "slug" si ricava da solo). */
public record CategoriaRequest(
        @NotBlank(message = "Scrivi il nome della categoria")
        @Size(max = 40, message = "Il nome può avere al massimo 40 caratteri")
        String nome) {

    public CategoriaRequest {
        nome = nome == null ? null : nome.strip();
    }
}
