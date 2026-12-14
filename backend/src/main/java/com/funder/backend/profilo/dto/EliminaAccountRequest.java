package com.funder.backend.profilo.dto;

import jakarta.validation.constraints.NotBlank;

/** Per eliminare l'account si riscrive la password (così non succede per sbaglio o da una sessione dimenticata aperta). */
public record EliminaAccountRequest(@NotBlank(message = "Scrivi la tua password per confermare") String password) {
}
