package com.funder.backend.admin.dto;

import jakarta.validation.constraints.NotNull;

public record SospensioneRequest(@NotNull(message = "Manca il valore") Boolean sospeso) {
}
