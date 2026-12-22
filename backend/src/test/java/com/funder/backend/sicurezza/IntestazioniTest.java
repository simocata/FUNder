package com.funder.backend.sicurezza;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Le intestazioni di sicurezza e la regola "le pagine del sito sono pubbliche, le API no". */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class IntestazioniTest {

    @Autowired MockMvc mvc;

    @Test
    void ogniRispostaHaLeIntestazioniDiSicurezza() throws Exception {
        mvc.perform(get("/api/categorie"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void inHttpsSiObbligaIlBrowserAUsareSempreHttps() throws Exception {
        mvc.perform(get("/api/categorie").secure(true))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=")));
    }

    @Test
    void lePagineDelSitoNonChiedonoIlLogin() throws Exception {
        // In sviluppo il sito lo serve Vite: qui la pagina non c'è (404), ma non viene chiesto il login (401)
        mvc.perform(get("/eventi/12")).andExpect(status().isNotFound());
        mvc.perform(get("/@qualcuno")).andExpect(status().isNotFound());
    }

    @Test
    void leApiPersonaliChiedonoAncoraIlLogin() throws Exception {
        mvc.perform(get("/api/me/eventi")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/utenti")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/inesistente")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }
}
