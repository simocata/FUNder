package com.funder.backend.sicurezza;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.comune.ErroreResponse;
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

/**
 * Le regole della "portineria" del backend: chi può entrare dove.
 *
 * <ul>
 *   <li>Visitatore (nessuna sessione): /api/auth/** e la spia /actuator/health</li>
 *   <li>Admin: tutto ciò che sta sotto /api/admin/**</li>
 *   <li>Tutto il resto: serve il login</li>
 * </ul>
 */
@Configuration
public class ConfigurazioneSicurezza {

    @Bean
    SecurityFilterChain catenaDiSicurezza(HttpSecurity http, ObjectMapper json, AccountRepository accountRepository,
                                          GestoreSessione gestoreSessione) throws Exception {
        http
            .authorizeHttpRequests(regole -> regole
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                // "Dai profili che segui" è personale: va prima della regola pubblica qui sotto
                .requestMatchers(HttpMethod.GET, "/api/eventi/seguiti").hasAnyRole("UTENTE", "ADMIN")
                // Elenco e dettaglio degli eventi e delle categorie: pubblici (leggere non serve il login)
                .requestMatchers(HttpMethod.GET, "/api/categorie", "/api/eventi", "/api/eventi/mappa", "/api/eventi/{id}", "/api/eventi/{id}/simili", "/condividi/{id}", "/api/eventi/{id}/partecipazione", "/api/eventi/{id}/iscrizione", "/api/geocodifica", "/api/geocodifica/citta", "/api/profili/{username}", "/api/profili/{username}/eventi",
                        "/media/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/eventi/{id}/visita", "/api/assistenza").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // Chi ha fatto il primo accesso con Google ma non ha finito la registrazione (permesso INCOMPLETO)
                // può solo vedere chi è, finire la registrazione ed eliminare l'account
                .requestMatchers(HttpMethod.GET, "/api/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/me/completa-registrazione").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/me").authenticated()
                .anyRequest().hasAnyRole("UTENTE", "ADMIN"))

            // Protezione CSRF con cookie XSRF-TOKEN (vedi SpaCsrfTokenRequestHandler)
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))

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
