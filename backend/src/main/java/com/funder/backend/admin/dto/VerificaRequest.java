package com.funder.backend.admin.dto;

import jakarta.validation.constraints.NotNull;

public record VerificaRequest(@NotNull Boolean verificato) {
}
