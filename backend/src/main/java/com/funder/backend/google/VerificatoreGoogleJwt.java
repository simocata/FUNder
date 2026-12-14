package com.funder.backend.google;

import com.funder.backend.comune.ErroreApplicazione;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;

/**
 * Il vero controllo: scarica le chiavi pubbliche di Google, verifica la firma, la scadenza,
 * chi ha emesso il biglietto (Google) e per chi è (il NOSTRO ID cliente, non quello di un'altra app).
 */
@Component
public class VerificatoreGoogleJwt implements VerificatoreGoogle {

    private static final String CHIAVI_GOOGLE = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> EMITTENTI = Set.of("https://accounts.google.com", "accounts.google.com");

    private final String clientId;
    private volatile JwtDecoder decodificatore;

    public VerificatoreGoogleJwt(@Value("${funder.google.client-id:}") String clientId) {
        this.clientId = clientId == null ? "" : clientId.strip();
    }

    @Override
    public boolean attivo() {
        return !clientId.isEmpty();
    }

    @Override
    public String clientId() {
        return clientId;
    }

    @Override
    public IdentitaGoogle verifica(String credenziale) {
        if (!attivo()) {
            throw ErroreApplicazione.nonDisponibile("GOOGLE_NON_ATTIVO", "L'accesso con Google non è attivo");
        }
        Jwt jwt;
        try {
            jwt = decodificatore().decode(credenziale);
        } catch (JwtException e) {
            throw ErroreApplicazione.nonAutenticato("GOOGLE_NON_VALIDO", "Non riesco a confermare il tuo accesso con Google");
        }
        String codice = jwt.getSubject();
        String email = jwt.getClaimAsString("email");
        if (codice == null || email == null || email.isBlank()) {
            throw ErroreApplicazione.nonAutenticato("GOOGLE_NON_VALIDO", "Google non ci ha dato la tua email");
        }
        // Può essere un testo ("true") o un booleano, a seconda di come Google lo scrive
        boolean verificata = "true".equalsIgnoreCase(String.valueOf(jwt.getClaim("email_verified")));
        return new IdentitaGoogle(codice, email.strip().toLowerCase(java.util.Locale.ROOT), verificata, jwt.getClaimAsString("name"));
    }

    private JwtDecoder decodificatore() {
        JwtDecoder d = decodificatore;
        if (d == null) {
            synchronized (this) {
                if (decodificatore == null) {
                    NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(CHIAVI_GOOGLE).build();
                    OAuth2TokenValidator<Jwt> emittente = jwt -> EMITTENTI.contains(jwt.getIssuer() == null ? "" : jwt.getIssuer().toString())
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Emittente non valido", null));
                    OAuth2TokenValidator<Jwt> destinatario = jwt -> jwt.getAudience() != null && jwt.getAudience().contains(clientId)
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Destinatario non valido", null));
                    nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                            List.of(new JwtTimestampValidator(Duration.ofSeconds(60)), emittente, destinatario)));
                    decodificatore = nimbus;
                }
                d = decodificatore;
            }
        }
        return d;
    }
}
