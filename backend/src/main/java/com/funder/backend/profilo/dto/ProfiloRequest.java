package com.funder.backend.profilo.dto;

import com.funder.backend.comune.Testi;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Le modifiche al proprio profilo. I testi facoltativi lasciati vuoti si cancellano. */
public record ProfiloRequest(
        @NotBlank(message = "Lo username non può restare vuoto")
        String username,

        @Size(max = 100, message = "Il nome può avere al massimo 100 caratteri")
        String nome,

        @Size(max = 150, message = "La bio può avere al massimo 150 caratteri")
        String bio,

        @Size(max = 500, message = "Il link può avere al massimo 500 caratteri")
        String link) {

    public ProfiloRequest {
        username = username == null ? null : username.strip();
        nome = nome == null || nome.isBlank() ? null : Testi.suUnaRiga(nome);
        bio = bio == null || bio.isBlank() ? null : bio.strip();
        link = link == null || link.isBlank() ? null : link.strip();
    }
}
