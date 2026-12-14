package com.funder.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Gli errori di chi chiama (formato sbagliato, indirizzo inesistente, ...) sono 4xx, mai 500. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class ErroriTest {

    @Autowired
    MockMvc mvc;

    @Test
    void tipoDiContenutoSbagliatoDa415NonDa500() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.TEXT_PLAIN).content("ciao"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codice").value("TIPO_NON_SUPPORTATO"));
    }

    @Test
    void richiestaNonAccettabileDa4xxNonDa500() throws Exception {
        mvc.perform(get("/api/auth/username-disponibile").param("username", "abc")
                        .accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable()); // 406: chi chiama chiede XML, noi parliamo JSON
    }

    @Test
    void metodoSbagliatoDa405() throws Exception {
        mvc.perform(get("/api/auth/login")).andExpect(status().isMethodNotAllowed());
    }
}
