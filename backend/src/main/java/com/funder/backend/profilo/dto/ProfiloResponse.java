package com.funder.backend.profilo.dto;

import com.funder.backend.account.Account;

/**
 * Il profilo pubblico: solo ciò che chiunque può vedere (mai email o data di nascita).
 * loSeguo vale null per i visitatori.
 */
public record ProfiloResponse(
        String username,
        String nome,
        String foto,
        String bio,
        String link,
        long seguaci,
        long seguiti,
        Boolean loSeguo,
        boolean sonoIo,
        boolean verificato) {

    public static ProfiloResponse da(Account a, long seguaci, long seguiti, Boolean loSeguo, boolean sonoIo) {
        return new ProfiloResponse(a.getUsername(), a.getNome(), a.getFoto() == null ? null : "/media/" + a.getFoto(),
                a.getBio(), a.getLink(), seguaci, seguiti, loSeguo, sonoIo, a.isVerificato());
    }
}
