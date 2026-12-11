package com.funder.backend.account.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Risposta al controllo dello username mentre si scrive. Il messaggio c'è solo se non è disponibile. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UsernameDisponibileResponse(boolean disponibile, String messaggio) {
}
