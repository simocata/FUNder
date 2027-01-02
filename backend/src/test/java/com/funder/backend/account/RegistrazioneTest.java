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
        registra("  Simo@Esempio.IT ", "tre-parole-a-caso", "Simo.Cata", NATO_NEL_2000, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("simo@esempio.it"))   // in minuscolo
                .andExpect(jsonPath("$.username").value("simo.cata"))      // in minuscolo
                .andExpect(jsonPath("$.emailVerificata").value(false))
                .andExpect(jsonPath("$.dataNascita").doesNotExist())        // mai fuori dal backend
                .andExpect(jsonPath("$.password").doesNotExist());

        Account salvato = accountRepository.findByUsername("simo.cata").orElseThrow();
        assertThat(salvato.getPasswordHash()).startsWith("$2").isNotEqualTo("tre-parole-a-caso"); // BCrypt
    }

    @Test
    void usernameGiaPresoAncheConMaiuscole() throws Exception {
        registra("uno@esempio.it", "tre-parole-a-caso", "simocata", NATO_NEL_2000, true).andExpect(status().isCreated());

        registra("due@esempio.it", "tre-parole-a-caso", "SimoCata", NATO_NEL_2000, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("USERNAME_PRESO"))
                .andExpect(jsonPath("$.campo").value("username"));
    }

    @Test
    void emailGiaRegistrata() throws Exception {
        registra("uno@esempio.it", "tre-parole-a-caso", "primo", NATO_NEL_2000, true).andExpect(status().isCreated());

        registra("UNO@esempio.it", "tre-parole-a-caso", "secondo", NATO_NEL_2000, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("EMAIL_GIA_REGISTRATA"));
    }

    @Test
    void menoDi14Anni() throws Exception {
        String tredicenne = LocalDate.now().minusYears(13).toString();
        registra("giovane@esempio.it", "tre-parole-a-caso", "giovane", tredicenne, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("ETA_MINIMA"))
                .andExpect(jsonPath("$.campo").value("dataNascita"));
    }

    @Test
    void usernameRiservatoOFormatoSbagliato() throws Exception {
        registra("a@esempio.it", "tre-parole-a-caso", "admin", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));

        registra("a@esempio.it", "tre-parole-a-caso", "funder_assistenza", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));

        for (String sbagliato : java.util.List.of("simo cata!", "...", "_._")) {
            registra("b@esempio.it", "tre-parole-a-caso", sbagliato, NATO_NEL_2000, true)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codice").value("USERNAME_NON_VALIDO"));
        }
    }

    @Test
    void lePasswordFaciliNonSiAccettano() throws Exception {
        for (String facile : java.util.List.of("password", "Password123!", "p4ssw0rd", "12345678", "19900131", "aaaaaaaa",
                "Juventus1897", "qwertyuiop", "nome.utente", "nome.utente99", "la.mia.email")) {
            registra("la.mia.email@esempio.it", facile, "nome.utente", NATO_NEL_2000, true)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codice").value("PASSWORD_TROPPO_FACILE"))
                    .andExpect(jsonPath("$.campo").value("password"));
        }
        // Contenere una parola comune va bene, se c'è altro
        registra("la.mia.email@esempio.it", "napoli-e-il-mare", "nome.utente", NATO_NEL_2000, true)
                .andExpect(status().isCreated());
    }

    @Test
    void passwordCortaETerminiNonAccettati() throws Exception {
        registra("c@esempio.it", "corta", "corta", NATO_NEL_2000, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("DATI_NON_VALIDI"))
                .andExpect(jsonPath("$.campo").value("password"));

        registra("d@esempio.it", "tre-parole-a-caso", "termini", NATO_NEL_2000, false)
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

        // 72 byte esatti (17 emoji e 4 lettere) sono ancora ammessi
        registra("emoji@esempio.it", "😀".repeat(17) + "xkwz", "emoji", NATO_NEL_2000, true)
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
        registra("e@esempio.it", "tre-parole-a-caso", "preso", NATO_NEL_2000, true).andExpect(status().isCreated());

        mvc.perform(get("/api/auth/username-disponibile").param("username", "libero"))
                .andExpect(jsonPath("$.disponibile").value(true));
        mvc.perform(get("/api/auth/username-disponibile").param("username", "PRESO"))
                .andExpect(jsonPath("$.disponibile").value(false))
                .andExpect(jsonPath("$.messaggio").value("Questo username è già preso"));
        mvc.perform(get("/api/auth/username-disponibile").param("username", "ab"))
                .andExpect(jsonPath("$.disponibile").value(false));
    }
}
