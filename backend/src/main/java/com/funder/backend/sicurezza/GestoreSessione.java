package com.funder.backend.sicurezza;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Il "banco accoglienza": dà il gettone (la sessione) a chi ha fatto login e lo ritira al logout.
 *
 * <p>Il nome dell'utente nella sessione è l'ID dell'account: così si possono chiudere tutte le
 * sessioni di un account (cambio password, sospensione, eliminazione) cercando per quel nome
 * nella tabella spring_session.
 */
@Component
public class GestoreSessione {

    private final SecurityContextRepository repository = new HttpSessionSecurityContextRepository();

    /** Da chiamare DOPO aver controllato la password. */
    public void avvia(long accountId, String ruolo, HttpServletRequest richiesta, HttpServletResponse risposta) {
        // Se c'era già una sessione (anche di un altro), cambia il gettone: protegge dal "session fixation"
        if (richiesta.getSession(false) != null) {
            richiesta.changeSessionId();
        }
        UserDetails utente = User.withUsername(String.valueOf(accountId))
                .password("")
                .authorities("ROLE_" + ruolo)
                .build();
        Authentication autenticazione = UsernamePasswordAuthenticationToken.authenticated(
                utente, null, utente.getAuthorities());
        SecurityContext contesto = SecurityContextHolder.createEmptyContext();
        contesto.setAuthentication(autenticazione);
        SecurityContextHolder.setContext(contesto);
        repository.saveContext(contesto, richiesta, risposta);
    }

    /** Logout: la sessione viene cancellata anche dal database. */
    public void chiudi(HttpServletRequest richiesta, HttpServletResponse risposta) {
        SecurityContextHolder.clearContext();
        HttpSession sessione = richiesta.getSession(false);
        if (sessione != null) {
            sessione.invalidate();
        }
    }
}
