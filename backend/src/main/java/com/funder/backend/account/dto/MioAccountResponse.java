package com.funder.backend.account.dto;

import com.funder.backend.account.Account;
import com.funder.backend.account.Ruolo;

/**
 * I dati del MIO account: li vede solo il proprietario, per questo c'è anche l'email.
 * La data di nascita non esce mai, nemmeno qui (serve solo per il controllo dell'età).
 */
public record MioAccountResponse(
        Long id,
        String email,
        String username,
        String nome,
        String foto,
        String bio,
        String link,
        Ruolo ruolo,
        boolean emailVerificata,
        boolean registrazioneCompletata,
        boolean haPassword,
        String copertina,
        boolean avvisiNuoviEventi,
        boolean avvisiPromemoria,
        boolean avvisiRiepilogo,
        boolean mostraPartecipazioni) {

    public static MioAccountResponse da(Account a) {
        return new MioAccountResponse(a.getId(), a.getEmail(), a.getUsername(), a.getNome(), a.getFoto() == null ? null : "/media/" + a.getFoto(),
                a.getBio(), a.getLink(), a.getRuolo(), a.isEmailVerificata(), a.isRegistrazioneCompletata(),
                a.getPasswordHash() != null, a.getCopertina() == null ? null : "/media/" + a.getCopertina(),
                a.isAvvisiNuoviEventi(), a.isAvvisiPromemoria(), a.isAvvisiRiepilogo(), a.isMostraPartecipazioni());
    }
}
