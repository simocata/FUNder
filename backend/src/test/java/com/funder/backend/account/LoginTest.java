package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import com.funder.backend.PuliziaSessioni;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Prova login, "chi sono?" e logout come farebbe il sito, tenendo il cookie di sessione.
 *
 * <p>Qui NON usiamo @Transactional: le sessioni vengono scritte dal database fuori dalla
 * "prova annullata" e resterebbero lì per sempre. Account e sessioni di prova si cancellano a mano.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class LoginTest {

    private static final String[] EMAIL_DI_PROVA = {"mario@funder.test", "google@funder.test"};

    private static final String PASSWORD = "password-giusta-123";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    Account account;

    @AfterEach
    void pulisci() {
        for (String email : EMAIL_DI_PROVA) {
            accountRepository.findByEmail(email).ifPresent(a -> {
                jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
                accountRepository.delete(a);
            });
        }
    }

    @BeforeEach
    void creaAccount() {
        pulisci(); // se un test precedente è stato interrotto, toglie gli avanzi
        account = accountRepository.saveAndFlush(Account.nuovo(
                "mario@funder.test", passwordEncoder.encode(PASSWORD), "mario.rossi", LocalDate.of(1990, 1, 1)));
    }

    private ResultActions login(String identificativo, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificativo\": \"%s\", \"password\": \"%s\"}".formatted(identificativo, password)));
    }

    private static Cookie sessione(MvcResult risultato) {
        return risultato.getResponse().getCookie("SESSION");
    }

    @Test
    void loginConEmailEPoiChiSono() throws Exception {
        MvcResult risultato = login("mario@funder.test", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("mario.rossi"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        Cookie cookie = sessione(risultato);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();   // il JavaScript del sito non può leggerlo

        mvc.perform(get("/api/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("mario@funder.test"))
                .andExpect(jsonPath("$.ruolo").value("UTENTE"));
    }

    @Test
    void loginConUsernameAncheConMaiuscoleESpazi() throws Exception {
        login("  Mario.Rossi ", PASSWORD).andExpect(status().isOk());
        login("MARIO@Funder.TEST", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void passwordSbagliataEUtenteInesistenteDannoLoStessoMessaggio() throws Exception {
        String sbagliataSuAccountVero = login("mario.rossi", "password-sbagliata")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("CREDENZIALI_NON_VALIDE"))
                .andReturn().getResponse().getContentAsString();

        String utenteInesistente = login("nessuno", "password-sbagliata")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(utenteInesistente).isEqualTo(sbagliataSuAccountVero);
    }

    @Test
    void passwordLunghissimaNonDaErrore500() throws Exception {
        login("mario.rossi", "😀".repeat(40)).andExpect(status().isUnauthorized());
    }

    @Test
    void accountSenzaPasswordComeChiEntraConGoogleNonPuoFareLoginClassico() throws Exception {
        accountRepository.saveAndFlush(accountSenzaPassword());
        login("solo.google", "qualsiasi-password").andExpect(status().isUnauthorized());
        // Nemmeno con la password finta che il backend usa per far durare il login sempre uguale
        login("solo.google", "password-finta-per-il-tempo-di-risposta").andExpect(status().isUnauthorized());
        login("google@funder.test", "password-finta-per-il-tempo-di-risposta").andExpect(status().isUnauthorized());
    }

    @Test
    void accountSospesoNonPuoEntrare() throws Exception {
        account.setSospeso(true);
        accountRepository.saveAndFlush(account);

        login("mario.rossi", PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("ACCOUNT_SOSPESO"));
        // Chi sbaglia la password non scopre nemmeno che l'account è sospeso
        login("mario.rossi", "sbagliata").andExpect(status().isUnauthorized());
    }

    @Test
    void chiSonoSenzaLoginDa401() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("NON_AUTENTICATO"));
    }

    @Test
    void dopoIlLogoutLaSessioneNonVaPiu() throws Exception {
        Cookie cookie = sessione(login("mario.rossi", PASSWORD).andExpect(status().isOk()).andReturn());
        mvc.perform(get("/api/me").cookie(cookie)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout").with(csrf()).cookie(cookie)).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void sessioneDiUnAccountSospesoDopoIlLoginVieneRifiutata() throws Exception {
        Cookie cookie = sessione(login("mario.rossi", PASSWORD).andExpect(status().isOk()).andReturn());

        account.setSospeso(true);
        accountRepository.saveAndFlush(account);

        mvc.perform(get("/api/me").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("NON_AUTENTICATO"));
    }

    @Test
    void unAccountSospesoDopoIlLoginNonPassaNemmenoSuGliAltriIndirizzi() throws Exception {
        account.setRuolo(Ruolo.ADMIN);
        accountRepository.saveAndFlush(account);
        Cookie cookie = sessione(login("mario.rossi", PASSWORD).andExpect(status().isOk()).andReturn());
        // Da admin la porta è aperta (l'indirizzo non esiste ancora: 404, non 401/403)
        mvc.perform(get("/api/admin/eventi").cookie(cookie)).andExpect(status().isNotFound());

        account.setSospeso(true);
        accountRepository.saveAndFlush(account);

        mvc.perform(get("/api/admin/eventi").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codice").value("NON_AUTENTICATO"));
    }

    @Test
    void seTolgonoIlRuoloAdminValeSubitoIlRuoloNuovo() throws Exception {
        account.setRuolo(Ruolo.ADMIN);
        accountRepository.saveAndFlush(account);
        Cookie cookie = sessione(login("mario.rossi", PASSWORD).andExpect(status().isOk()).andReturn());
        mvc.perform(get("/api/admin/eventi").cookie(cookie)).andExpect(status().isNotFound());

        account.setRuolo(Ruolo.UTENTE);
        accountRepository.saveAndFlush(account);

        mvc.perform(get("/api/admin/eventi").cookie(cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("ACCESSO_NEGATO"));
    }

    @Test
    void ilLoginSenzaTimbroCsrfVieneRifiutato() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificativo\": \"mario.rossi\", \"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("CSRF_NON_VALIDO"));
    }

    @Test
    void sottoAdminSoloGliAdmin() throws Exception {
        Cookie cookie = sessione(login("mario.rossi", PASSWORD).andExpect(status().isOk()).andReturn());
        mvc.perform(get("/api/admin/eventi").cookie(cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("ACCESSO_NEGATO"));
    }

    private Account accountSenzaPassword() {
        Account googler = Account.nuovo("google@funder.test", null, "solo.google", LocalDate.of(1995, 5, 5));
        return googler;
    }
}
