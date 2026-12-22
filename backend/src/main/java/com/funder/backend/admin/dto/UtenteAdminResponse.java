package com.funder.backend.admin.dto;

import com.funder.backend.account.Account;
import com.funder.backend.account.Ruolo;
import java.time.Instant;

/** Un account come lo vede l'admin (con l'email: serve per capire chi è). Mai password o data di nascita. */
public record UtenteAdminResponse(Long id, String username, String nome, String email, Ruolo ruolo,
                                  boolean sospeso, boolean emailVerificata, boolean verificato, Instant creatoIl) {

    public static UtenteAdminResponse da(Account a) {
        return new UtenteAdminResponse(a.getId(), a.getUsername(), a.getNome(), a.getEmail(), a.getRuolo(),
                a.isSospeso(), a.isEmailVerificata(), a.isVerificato(), a.getCreatoIl());
    }
}
