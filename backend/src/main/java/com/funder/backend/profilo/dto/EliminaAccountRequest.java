package com.funder.backend.profilo.dto;

/** Per eliminare l'account si riscrive la password (chi non ne ha una, perché entra con Google, scrive ELIMINA) (così non succede per sbaglio o da una sessione dimenticata aperta). */
public record EliminaAccountRequest(String password, String conferma) {
}
