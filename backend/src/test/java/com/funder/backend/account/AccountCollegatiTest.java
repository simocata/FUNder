package com.funder.backend.account;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.sicurezza.GestoreSessione;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Il cambio account stile Instagram, provato come farebbe il sito (tenendo il cookie di sessione).
 * Niente @Transactional, come in LoginTest: account e sessioni di prova si cancellano a mano.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class AccountCollegatiTest {

    private static final String PASSWORD = "password-giusta-123";
    private static final String[] NOMI = {"persona", "associazione", "terzo", "quarto", "quinto", "sesto"};

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    GestoreSessione gestoreSessione;

    final Map<String, Account> account = new HashMap<>();

    /** Il cookie SESSION attuale: cambia a ogni login e cambio account (protezione dal session fixation). */
    Cookie sessione;

    @AfterEach
    void pulisci() {
        for (String nome : NOMI) {
            accountRepository.findByEmail(nome + "@collegati.test").ifPresent(a -> {
                jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
                accountRepository.delete(a);
            });
        }
    }

    @BeforeEach
    void creaAccount() {
        pulisci();
        for (String nome : NOMI) {
            account.put(nome, accountRepository.saveAndFlush(Account.nuovo(
                    nome + "@collegati.test", passwordEncoder.encode(PASSWORD), "collegati." + nome,
                    LocalDate.of(1990, 1, 1))));
        }
        sessione = null;
    }

    private ResultActions esegui(MockHttpServletRequestBuilder richiesta) throws Exception {
        if (sessione != null) {
            richiesta.cookie(sessione);
        }
        ResultActions risultato = mvc.perform(richiesta);
        MvcResult fatto = risultato.andReturn();
        Cookie nuovo = fatto.getResponse().getCookie("SESSION");
        if (nuovo != null) {
            sessione = nuovo.getMaxAge() == 0 ? null : nuovo;
        }
        return risultato;
    }

    private ResultActions login(String nome, boolean aggiungi) throws Exception {
        return esegui(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificativo\": \"collegati.%s\", \"password\": \"%s\", \"aggiungi\": %s}"
                        .formatted(nome, PASSWORD, aggiungi)));
    }

    private ResultActions cambia(String nome) throws Exception {
        return esegui(post("/api/me/account-collegati/cambia").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\": %d}".formatted(account.get(nome).getId())));
    }

    private ResultActions elenco() throws Exception {
        return esegui(get("/api/me/account-collegati"));
    }

    @Test
    void siAggiungeUnSecondoAccountESiPassaDallUnoAllAltroSenzaPassword() throws Exception {
        login("persona", false).andExpect(status().isOk());
        login("associazione", true).andExpect(status().isOk());

        elenco().andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].username").value("collegati.persona"))
                .andExpect(jsonPath("$[0].attivo").value(false))
                .andExpect(jsonPath("$[1].username").value("collegati.associazione"))
                .andExpect(jsonPath("$[1].attivo").value(true));
        esegui(get("/api/me")).andExpect(jsonPath("$.username").value("collegati.associazione"));

        cambia("persona").andExpect(status().isOk()).andExpect(jsonPath("$.username").value("collegati.persona"));
        esegui(get("/api/me")).andExpect(jsonPath("$.username").value("collegati.persona"));
        elenco().andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].attivo").value(true));
    }

    @Test
    void unLoginNormaleDimenticaGliAltriAccount() throws Exception {
        login("persona", false);
        login("associazione", true);
        login("terzo", false);

        elenco().andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("collegati.terzo"));
        cambia("persona").andExpect(status().isNotFound());
    }

    @Test
    void nonSiPassaAUnAccountMaiCollegato() throws Exception {
        login("persona", false);
        cambia("associazione").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codice").value("ACCOUNT_NON_COLLEGATO"));
        esegui(get("/api/me")).andExpect(jsonPath("$.username").value("collegati.persona"));
    }

    @Test
    void alMassimoCinqueAccount() throws Exception {
        login("persona", false);
        for (String nome : new String[] {"associazione", "terzo", "quarto", "quinto"}) {
            login(nome, true).andExpect(status().isOk());
        }
        login("sesto", true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("TROPPI_ACCOUNT"));
        // Rientrare in un account già collegato non conta come nuovo
        login("terzo", true).andExpect(status().isOk());
        elenco().andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void unAccountCheChiudeLeSessioniSparisceDallElenco() throws Exception {
        login("persona", false);
        login("associazione", true);

        // Come dopo un cambio password di "persona" fatto da un altro dispositivo
        gestoreSessione.chiudiTutte(account.get("persona").getId());

        elenco().andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("collegati.associazione"));
        cambia("persona").andExpect(status().isNotFound());
    }

    @Test
    void unAccountSospesoSparisceDallElenco() throws Exception {
        login("persona", false);
        login("associazione", true);
        jdbc.update("update account set sospeso = true where id = ?", account.get("persona").getId());

        elenco().andExpect(jsonPath("$.length()").value(1));
        cambia("persona").andExpect(status().isNotFound());
    }

    @Test
    void esciDaQuestoPassaAllAltroPoiEsceDelTutto() throws Exception {
        login("persona", false);
        login("associazione", true);

        esegui(post("/api/me/account-collegati/esci").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("collegati.persona"));
        elenco().andExpect(jsonPath("$.length()").value(1));

        esegui(post("/api/me/account-collegati/esci").with(csrf())).andExpect(status().isNoContent());
        esegui(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEsceDaTuttiGliAccount() throws Exception {
        login("persona", false);
        login("associazione", true);

        esegui(post("/api/auth/logout").with(csrf())).andExpect(status().isNoContent());
        esegui(get("/api/me")).andExpect(status().isUnauthorized());
        login("terzo", true); // "aggiungi" senza nessuno dentro è un login normale
        elenco().andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void lElencoMostraGliAvvisiNonLettiDiOgniAccount() throws Exception {
        jdbc.update("insert into notifica (account_id, testo) values (?, 'uno'), (?, 'due'), (?, 'letta')",
                account.get("persona").getId(), account.get("persona").getId(), account.get("persona").getId());
        jdbc.update("update notifica set letta = true where account_id = ? and testo = 'letta'",
                account.get("persona").getId());
        login("persona", false);
        login("associazione", true);

        elenco().andExpect(jsonPath("$[0].avvisiNonLetti").value(2))
                .andExpect(jsonPath("$[1].avvisiNonLetti").value(0));
    }

    @Test
    void senzaLoginNonSiVedeNiente() throws Exception {
        esegui(get("/api/me/account-collegati")).andExpect(status().isUnauthorized());
    }
}
