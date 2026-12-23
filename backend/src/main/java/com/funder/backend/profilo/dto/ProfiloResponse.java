package com.funder.backend.profilo.dto;

import java.util.List;
import com.funder.backend.account.Account;

/**
 * Il profilo pubblico: solo ciò che chiunque può vedere (mai email o data di nascita).
 * loSeguo vale null per i visitatori; campanella è null se non lo seguo (accesa = avvisi sui nuovi eventi).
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
        boolean verificato,
        String copertina,
        long eventiPubblicati,
        List<String> categorie,
        Boolean campanella) {

    public static ProfiloResponse da(Account a, long seguaci, long seguiti, Boolean loSeguo, boolean sonoIo,
                                     long eventiPubblicati, List<String> categorie, Boolean campanella) {
        return new ProfiloResponse(a.getUsername(), a.getNome(), a.getFoto() == null ? null : "/media/" + a.getFoto(),
                a.getBio(), a.getLink(), seguaci, seguiti, loSeguo, sonoIo, a.isVerificato(),
                a.getCopertina() == null ? null : "/media/" + a.getCopertina(), eventiPubblicati, categorie, campanella);
    }
}
