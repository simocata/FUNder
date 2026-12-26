package com.funder.backend.sicurezza;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.comune.ErroreResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

/**
 * Le regole della "portineria" del backend: chi può entrare dove.
 *
 * <ul>
 *   <li>Visitatore (nessuna sessione): /api/auth/**, la spia /actuator/health, la lettura degli eventi e le pagine del sito</li>
 *   <li>Admin: tutto ciò che sta sotto /api/admin/**</li>
 *   <li>Tutto il resto delle API: serve il login</li>
 * </ul>
 */
@Configuration
public class ConfigurazioneSicurezza {

    @Bean
    SecurityFilterChain catenaDiSicurezza(HttpSecurity http, ObjectMapper json, AccountRepository accountRepository,
                                          GestoreSessione gestoreSessione) throws Exception {
        http
            .authorizeHttpRequests(regole -> regole
                // Gli inoltri interni (pagina del sito, pagina di errore) sono già passati dal controllo
                .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                // "Dai profili che segui" è personale: va prima della regola pubblica qui sotto
                .requestMatchers(HttpMethod.GET, "/api/eventi/seguiti").hasAnyRole("UTENTE", "ADMIN")
                // Elenco e dettaglio degli eventi e delle categorie: pubblici (leggere non serve il login)
                .requestMatchers(HttpMethod.GET, "/api/categorie", "/api/eventi", "/api/eventi/mappa", "/api/eventi/{id}", "/api/eventi/{id}/simili", "/condividi/{id}", "/api/eventi/{id}/partecipazione", "/api/eventi/{id}/chi-ci-va", "/api/eventi/{id}/domande", "/api/eventi/{id}/recensioni", "/api/profili/{username}/recensioni", "/api/profili/{username}/seguaci", "/api/profili/{username}/seguiti", "/api/profili/{username}/passati", "/api/eventi/{id}/iscrizione", "/api/geocodifica", "/api/geocodifica/citta", "/api/geocodifica/suggerimenti", "/api/profili/{username}", "/api/profili/{username}/eventi",
                        "/media/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/eventi/{id}/visita", "/api/assistenza").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // Chi ha fatto il primo accesso con Google ma non ha finito la registrazione (permesso INCOMPLETO)
                // può solo vedere chi è, finire la registrazione ed eliminare l'account
                .requestMatchers(HttpMethod.GET, "/api/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/me/completa-registrazione").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/me").authenticated()
                // Cambio account: anche chi non ha ancora finito la registrazione con Google può tornare a un altro account
                .requestMatchers("/api/me/account-collegati", "/api/me/account-collegati/**").authenticated()
                // Tutto il resto delle API e della spia chiede il login: un indirizzo nuovo nasce quindi chiuso.
                // Qui l'indirizzo si confronta già decodificato, cioè come lo leggeranno i controller.
                .requestMatchers("/api/**", "/actuator/**").hasAnyRole("UTENTE", "ADMIN")
                // Quello che rimane è il sito React, che online è servito dal backend (vedi ConfigurazioneSito):
                // pagine, script e immagini si leggono senza login
                .requestMatchers(HttpMethod.GET, "/**").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/**").permitAll()
                .anyRequest().hasAnyRole("UTENTE", "ADMIN"))

            // Protezione CSRF con cookie XSRF-TOKEN (vedi SpaCsrfTokenRequestHandler)
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))

            // Intestazioni di sicurezza: oltre a quelle già messe da Spring (nosniff, X-Frame-Options,
            // Cache-Control e, solo in HTTPS, Strict-Transport-Security)
            .headers(intestazioni -> intestazioni
                .contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                        "geolocation=(self), camera=(), microphone=(), payment=(), usb=()")))

            // A ogni richiesta rilegge dal database ruolo e sospensione di chi ha la sessione
            .addFilterAfter(new ControlloSessione(accountRepository, gestoreSessione), AnonymousAuthenticationFilter.class)

            // Niente "ricordo la pagina che volevi vedere": in un'API non serve, e creerebbe
            // una sessione (salvata 30 giorni nel database) per ogni visitatore anonimo
            .requestCache(cache -> cache.disable())

            // Niente pagine di login di Spring: il login lo fa il sito React tramite le nostre API
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)

            // Errori di sicurezza nel nostro formato unico
            .exceptionHandling(errori -> errori
                .authenticationEntryPoint((richiesta, risposta, e) -> scriviErrore(json, risposta,
                        HttpStatus.UNAUTHORIZED, "NON_AUTENTICATO", "Devi accedere per continuare"))
                .accessDeniedHandler((richiesta, risposta, e) -> {
                    if (e instanceof CsrfException) {
                        scriviErrore(json, risposta, HttpStatus.FORBIDDEN, "CSRF_NON_VALIDO",
                                "La sessione della pagina è scaduta: ricarica e riprova");
                    } else {
                        scriviErrore(json, risposta, HttpStatus.FORBIDDEN, "ACCESSO_NEGATO",
                                "Non hai il permesso di farlo");
                    }
                }));

        return http.build();
    }

    /**
     * Content-Security-Policy: da dove la pagina può caricare script, stili, immagini, ...
     * Se un giorno entrasse nella pagina del codice estraneo, il browser si rifiuterebbe di eseguirlo.
     * <ul>
     *   <li>script: solo i nostri file e il pulsante di Google (niente script scritti dentro la pagina);</li>
     *   <li>stili: anche "inline", perché Leaflet e React posizionano gli elementi con lo stile;</li>
     *   <li>immagini: le nostre, i riquadri della mappa di OpenStreetMap e le foto profilo di Google.</li>
     * </ul>
     */
    static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://accounts.google.com/gsi/client",
            "style-src 'self' 'unsafe-inline' https://accounts.google.com/gsi/style",
            "img-src 'self' data: blob: https://tile.openstreetmap.org https://*.googleusercontent.com",
            "font-src 'self' data:",
            "connect-src 'self' https://accounts.google.com/gsi/",
            "frame-src https://accounts.google.com/gsi/",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    /** Le password vengono "macinate" con BCrypt: non si torna indietro. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private static void scriviErrore(ObjectMapper json, HttpServletResponse risposta,
                                     HttpStatus stato, String codice, String messaggio) throws IOException {
        risposta.setStatus(stato.value());
        risposta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        risposta.setCharacterEncoding("UTF-8");
        json.writeValue(risposta.getOutputStream(), new ErroreResponse(codice, messaggio));
    }
}
