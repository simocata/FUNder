package com.funder.backend.admin.dto;

import jakarta.validation.constraints.NotNull;

public record AttivaCategoriaRequest(@NotNull(message = "Manca il valore") Boolean attiva) {
}
