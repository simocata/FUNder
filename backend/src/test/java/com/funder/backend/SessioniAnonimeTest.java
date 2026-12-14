package com.funder.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

/**
 * Un visitatore anonimo non deve ricevere una sessione: sarebbe una riga nel database,
 * valida 30 giorni, per ogni persona che apre il sito.
 *
 * <p>Si prova contro un server VERO (non MockMvc), così i filtri di sicurezza sono quelli dell'app.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(PuliziaSessioni.class)
class SessioniAnonimeTest {

    @LocalServerPort
    int porta;

    @Test
    void unAnonimoNonRiceveCookieDiSessione() {
        ResponseEntity<String> risposta = RestClient.create("http://localhost:" + porta)
                .get().uri("/api/me")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (richiesta, r) -> { }) // il 401 è quello che ci aspettiamo
                .toEntity(String.class);

        assertThat(risposta.getStatusCode().value()).isEqualTo(401);
        List<String> cookie = risposta.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE);
        assertThat(cookie).noneMatch(c -> c.startsWith("SESSION"));
    }
}
