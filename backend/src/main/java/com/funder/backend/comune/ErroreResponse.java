package com.funder.backend.comune;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Il formato unico degli errori che il backend manda al sito, per esempio:
 * { "codice": "DATA_NEL_PASSATO", "messaggio": "La data non può essere nel passato", "campo": "inizio" }
 *
 * @param codice    sigla fissa, per il codice del sito (non cambia mai)
 * @param messaggio testo leggibile, da mostrare alla persona
 * @param campo     il campo del modulo che ha il problema (facoltativo)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroreResponse(String codice, String messaggio, String campo) {

    public ErroreResponse(String codice, String messaggio) {
        this(codice, messaggio, null);
    }
}
