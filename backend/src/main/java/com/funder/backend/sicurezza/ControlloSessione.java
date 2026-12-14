package com.funder.backend.sicurezza;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Il "controllo del biglietto" a ogni richiesta: la sessione dura fino a 30 giorni, ma ruolo e
 * sospensione dell'account possono cambiare nel frattempo. Qui si rileggono dal database:
 * <ul>
 *   <li>account cancellato o sospeso: la sessione viene chiusa e la richiesta passa come anonima (401);</li>
 *   <li>ruolo cambiato (es. tolto ADMIN): vale subito il ruolo nuovo, non quello del giorno del login.</li>
 * </ul>
 *
 * <p>NON è un @Component: Spring Boot registrerebbe i filtri-bean anche fuori dalla catena di sicurezza.
 * Lo crea ConfigurazioneSicurezza e lo mette al posto giusto.
 */
@RequiredArgsConstructor
class ControlloSessione extends OncePerRequestFilter {

    private final AccountRepository accountRepository;
    private final GestoreSessione gestoreSessione;

    @Override
    protected void doFilterInternal(HttpServletRequest richiesta, HttpServletResponse risposta, FilterChain catena)
            throws ServletException, IOException {
        Authentication autenticazione = SecurityContextHolder.getContext().getAuthentication();
        if (autenticazione != null && autenticazione.isAuthenticated()
                && !(autenticazione instanceof AnonymousAuthenticationToken)) {
            Optional<Account> account = idDa(autenticazione)
                    .flatMap(accountRepository::findById)
                    .filter(a -> !a.isSospeso());
            if (account.isEmpty()) {
                gestoreSessione.chiudi(richiesta, risposta);
                SecurityContext contesto = SecurityContextHolder.createEmptyContext();
                contesto.setAuthentication(new AnonymousAuthenticationToken(
                        "anonimo", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
                SecurityContextHolder.setContext(contesto);
            } else if (!haGliStessiPermessi(autenticazione, account.get())) {
                SecurityContext contesto = SecurityContextHolder.createEmptyContext();
                contesto.setAuthentication(
                        GestoreSessione.autenticazione(account.get().getId(), account.get().getRuolo().name()));
                SecurityContextHolder.setContext(contesto); // solo per questa richiesta
            }
        }
        catena.doFilter(richiesta, risposta);
    }

    private static Optional<Long> idDa(Authentication autenticazione) {
        try {
            return Optional.of(Long.parseLong(autenticazione.getName()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static boolean haGliStessiPermessi(Authentication autenticazione, Account account) {
        return autenticazione.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + account.getRuolo().name()));
    }
}
