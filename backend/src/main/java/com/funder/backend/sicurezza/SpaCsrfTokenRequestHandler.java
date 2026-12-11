package com.funder.backend.sicurezza;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

/**
 * Protezione CSRF adatta a un sito React (dalla documentazione di Spring Security).
 *
 * <p>Il backend mette il token in un cookie "XSRF-TOKEN" leggibile dal JavaScript del sito;
 * il sito lo rimanda nell'intestazione "X-XSRF-TOKEN" a ogni richiesta che cambia qualcosa.
 * Un sito estraneo non può leggere il cookie, quindi non può copiare il token.
 */
final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestHandler semplice = new CsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
        // Protezione BREACH quando il token finisce nella pagina
        this.xor.handle(request, response, csrfToken);
        // Carica subito il token, così il cookie viene sempre mandato al sito
        csrfToken.get();
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        String intestazione = request.getHeader(csrfToken.getHeaderName());
        // Dall'intestazione (React) arriva il valore "semplice" del cookie
        return (StringUtils.hasText(intestazione) ? this.semplice : this.xor)
                .resolveCsrfTokenValue(request, csrfToken);
    }
}
