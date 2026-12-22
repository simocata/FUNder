package com.funder.backend.evento.dto;

import com.funder.backend.account.Account;

/** Chi organizza l'evento: solo i dati pubblici del profilo. */
public record OrganizzatoreResponse(String username, String nome, String foto, boolean verificato) {

    public static OrganizzatoreResponse da(Account account) {
        return new OrganizzatoreResponse(account.getUsername(), account.getNome(),
                account.getFoto() == null ? null : "/media/" + account.getFoto(), account.isVerificato());
    }
}
