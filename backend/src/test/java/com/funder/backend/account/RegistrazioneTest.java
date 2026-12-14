package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prova la registrazione "da fuori", come farebbe il sito: richieste HTTP vere al backend.
 * Ogni test viene annullato alla fine (@Transactional): nel database non resta niente.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class RegistrazioneTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    private static final String NATO_NEL_2000 = "2000-05-17";

    private ResultActions registra(String email, String password, String username, String dataNascita,
                                   boolean accettoTermini) throws Exception {
        String json = """
                {"email": "%s", "password": "%s", "username": "%s", "dataNascita": "%s", "accettoTermini": %s}
                """.formatted(email, password, username, dataNascita, accettoTermini);
        return mvc.perform(post("/api/auth/registrazione").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void registrazioneRiuscita() throws Exception {
        registra("  Simo@Esempio.IT ", "password123", "Simo.Cata", NATO_NEL_2000, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("simo@esempio.it"))   // in minuscolo
                .andExpect(jsonPath("$.username").value("simo.cata"))      // in minuscolo
                .andExpect(jsonPath("$.emailVerificata").value(false))
                .andExpect(jsonPath("$.dataNascita").doesNotExist())        // mai fuori dal backend
                .andExpect(jsonPath("$.password").doesNotExist());

        Account salvato = accountRepository.findByUsername("simo.cata").orElseThrow();
        assertThat(salvato.getPasswordHash()).startsWith("$2").isNotEqualTo("password123"); // BCrypt
    }

    @Test
    void usernameGiaPresoAncheConMaiuscole() throws Exception {
        registra("uno@esempio.it", "password123", "simocata", NATO_NEL_2000, true).andExpect(status().isCreated());

        registra("due@esempio.it", "password123", "SimoCata", NATO_NEL_2000, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("USERNAME_PRESO"))
                .andExpect(jsonPath("$.campo").value("username"));
    }

    @Test
    void emailGiaRegistrata() throws Exception {
        registra("uno@esempio.it", "password123", "primo", NATO_NEL_2000, true).andExpect(status().isCreated());

        registra("UNO@esempio.it", "password123", "secondo", NATO_NEL_2000, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("EMAIL_GIA_REGISTRATA"));
    }

    @Test
    void menoDi14Anni() throws Exception {
        String tredicenne = LocalDate.now().minusYears(13).toString();
        registra("giovane@esempio.it", "password123", "giovane", tredicenne, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("ETA_MINIMA"))
                .andExpect(jsonPath("$.campo").value("dataNascita"));
    }

    @Test
    void usernameRiservatoOFormatoSbagliato() throws Exception {
        registra("a@esempio.it", "password123", "admin", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));

        registra("b@esempio.it", "password123", "simo cata!", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_NON_VALIDO"));
    }

    @Test
    void passwordCortaETerminiNonAccettati() throws Exception {
        registra("c@esempio.it", "corta", "corta", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("DATI_NON_VALIDI"))
                .andExpect(jsonPath("$.campo").value("password"));

        registra("d@esempio.it", "password123", "termini", NATO_NEL_2000, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campo").value("accettoTermini"));
    }

    @Test
    void passwordPiuLungaDi72ByteDaUnErrore400NonUn500() throws Exception {
        String trentaEmoji = "😀".repeat(30); // 30 caratteri ma 120 byte
        registra("emoji@esempio.it", trentaEmoji, "emoji", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PASSWORD_TROPPO_LUNGA"))
                .andExpect(jsonPath("$.campo").value("password"));

        // 72 byte esatti (18 emoji) sono ancora ammessi
        registra("emoji@esempio.it", "😀".repeat(18), "emoji", NATO_NEL_2000, true)
                .andExpect(status().isCreated());
    }

    @Test
    void senzaTimbroCsrfVieneRifiutata() throws Exception {
        mvc.perform(post("/api/auth/registrazione").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("CSRF_NON_VALIDO"));
    }

    @Test
    void controlloUsernameDisponibile() throws Exception {
        registra("e@esempio.it", "password123", "preso", NATO_NEL_2000, true).andExpect(status().isCreated());

        mvc.perform(get("/api/auth/username-disponibile").param("username", "libero"))
                .andExpect(jsonPath("$.disponibile").value(true));
        mvc.perform(get("/api/auth/username-disponibile").param("username", "PRESO"))
                .andExpect(jsonPath("$.disponibile").value(false))
                .andExpect(jsonPath("$.messaggio").value("Questo username è già preso"));
        mvc.perform(get("/api/auth/username-disponibile").param("username", "ab"))
                .andExpect(jsonPath("$.disponibile").value(false));
    }
}
