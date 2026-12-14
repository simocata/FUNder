package com.funder.backend.admin.dto;

import jakarta.validation.constraints.NotNull;

public record VisibilitaRequest(@NotNull(message = "Manca il valore") Boolean visibile) {
}
