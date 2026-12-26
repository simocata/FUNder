package com.funder.backend.sicurezza;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.comune.ErroreApplicazione;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Dopo troppi tentativi di fila arriva un 429, anche con la password giusta. */
@SpringBootTest(properties = "funder.limiti.attivi=true")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class LimitiTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private ResultActions login(String indirizzo, String chi, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).with(r -> {
            r.setRemoteAddr(indirizzo);
            return r;
        }).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificativo\":\"" + chi + "\",\"password\":\"" + password + "\"}"));
    }

    private void account(String username) {
        accountRepository.saveAndFlush(Account.nuovo(username + "@funder.test",
                passwordEncoder.encode("password-giusta"), username, LocalDate.of(1990, 1, 1)));
    }

    @Test
    void dopoCinquePasswordSbagliateSiAspetta() throws Exception {
        account("limite.uno");
        for (int i = 0; i < 5; i++) {
            login("10.0.0.1", "limite.uno", "sbagliata").andExpect(status().isUnauthorized());
        }
        login("10.0.0.1", "LIMITE.UNO", "password-giusta").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codice").value("TROPPI_TENTATIVI"));
        // Il proprietario, da un altro indirizzo, entra lo stesso
        login("10.0.0.2", "limite.uno", "password-giusta").andExpect(status().isOk());
    }

    @Test
    void unLoginRiuscitoAzzeraIlConteggio() throws Exception {
        account("limite.due");
        for (int giro = 0; giro < 2; giro++) {
            for (int i = 0; i < 4; i++) {
                login("10.0.0.3", "limite.due", "sbagliata").andExpect(status().isUnauthorized());
            }
            login("10.0.0.3", "limite.due", "password-giusta").andExpect(status().isOk());
        }
    }

    @Test
    void ancheIlRecuperoPasswordHaUnFreno() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/auth/password-dimenticata").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nessuno.limite@funder.test\"}"))
                    .andExpect(status().is(i < 3 ? 202 : 429));
        }
    }

    @Test
    void passataLaFinestraSiRicomincia() {
        Instant[] adesso = {Instant.parse("2026-01-01T10:00:00Z")};
        Clock orologio = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zona) { return this; }
            @Override public Instant instant() { return adesso[0]; }
        };
        Limitatore limitatore = new Limitatore(orologio, true);
        for (int i = 0; i < 5; i++) {
            limitatore.consuma(Limitatore.Regola.LOGIN_ACCOUNT, "x");
        }
        assertThatThrownBy(() -> limitatore.consuma(Limitatore.Regola.LOGIN_ACCOUNT, "x"))
                .isInstanceOf(ErroreApplicazione.class);
        adesso[0] = adesso[0].plus(Duration.ofMinutes(15));
        assertThatCode(() -> limitatore.consuma(Limitatore.Regola.LOGIN_ACCOUNT, "x")).doesNotThrowAnyException();
    }

    @Test
    void chiProvaDaTantiIndirizziSiFermaMaIlProprietarioEntra() throws Exception {
        account("limite.sparso");
        login("10.9.0.1", "limite.sparso", "password-giusta").andExpect(status().isOk()); // da casa sua
        for (int i = 0; i < 20; i++) {
            login("10.9.1." + i, "limite.sparso", "sbagliata" + i).andExpect(status().isUnauthorized());
        }
        // Gli spazi e le maiuscole non fanno ripartire il conto
        login("10.9.2.1", " Limite.Sparso ", "sbagliata").andExpect(status().isTooManyRequests());
        login("10.9.0.1", "limite.sparso", "password-giusta").andExpect(status().isOk());
    }

    /** Prima bastava riempire la memoria con richieste inutili per far dimenticare tutti i blocchi. */
    @Test
    void riempireUnElencoNonCancellaGliAltri() {
        Limitatore limitatore = new Limitatore(Clock.systemUTC(), true);
        for (int i = 0; i < 5; i++) {
            limitatore.consuma(Limitatore.Regola.LOGIN_ACCOUNT, "bloccato");
        }
        for (int i = 0; i < 3 * Limitatore.MAX_VOCI; i++) {
            limitatore.consuma(Limitatore.Regola.VISITA_EVENTO, "visita" + i);
        }
        assertThatThrownBy(() -> limitatore.consuma(Limitatore.Regola.LOGIN_ACCOUNT, "bloccato"))
                .isInstanceOf(ErroreApplicazione.class);
        // Dentro lo stesso elenco si dimentica solo il più vecchio
        assertThatThrownBy(() -> limitatore.consuma(Limitatore.Regola.VISITA_EVENTO, "visita" + (3 * Limitatore.MAX_VOCI - 1)))
                .isInstanceOf(ErroreApplicazione.class);
        assertThatCode(() -> limitatore.consuma(Limitatore.Regola.VISITA_EVENTO, "visita0")).doesNotThrowAnyException();
    }

    @Test
    void leVisiteAEventiInventatiNonSiContano() throws Exception {
        for (int i = 0; i < 2; i++) { // se si contassero, la seconda sarebbe un 429
            mvc.perform(post("/api/eventi/999999999/visita").with(csrf())).andExpect(status().isNotFound());
        }
    }

    @Test
    void iscriversiHaUnFreno() throws Exception {
        account("limite.iscrizioni");
        String io = String.valueOf(accountRepository.findByUsername("limite.iscrizioni").orElseThrow().getId());
        for (int i = 0; i <= 30; i++) {
            mvc.perform(put("/api/eventi/999999999/iscrizione").with(csrf()).with(user(io).roles("UTENTE"))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"persone\":1}")).andExpect(status().is(i < 30 ? 404 : 429));
        }
    }

    @Test
    void provareLaPasswordDalleImpostazioniHaUnFreno() throws Exception {
        account("limite.impostazioni");
        String io = String.valueOf(accountRepository.findByUsername("limite.impostazioni").orElseThrow().getId());
        for (int i = 0; i <= 5; i++) {
            mvc.perform(put("/api/me/password").with(csrf()).with(user(io).roles("UTENTE")).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"passwordAttuale\":\"sbagliata\",\"nuovaPassword\":\"tre-parole-a-caso\"}")).andExpect(status().is(i < 5 ? 400 : 429));
        }
        // Il conto è lo stesso anche per «Cambia email»
        mvc.perform(post("/api/me/cambia-email").with(csrf()).with(user(io).roles("UTENTE")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passwordAttuale\":\"password-giusta\",\"nuovaEmail\":\"limite.nuova@funder.test\"}")).andExpect(status().isTooManyRequests());
    }

    @Test
    void ilControlloDelloUsernameHaUnFrenoLargo() throws Exception {
        for (int i = 0; i < 120; i++) {
            mvc.perform(get("/api/auth/username-disponibile").param("username", "nome" + i)
                    .with(r -> { r.setRemoteAddr("10.0.0.9"); return r; })).andExpect(status().isOk());
        }
        mvc.perform(get("/api/auth/username-disponibile").param("username", "altro")
                .with(r -> { r.setRemoteAddr("10.0.0.9"); return r; })).andExpect(status().isTooManyRequests());
    }
}
