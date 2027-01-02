package com.funder.backend.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.comune.ErroreApplicazione;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;

/** "Continua con Google" con un Google finto: il vero controllo del biglietto non si può provare senza internet. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@org.springframework.transaction.annotation.Transactional
class GoogleTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean VerificatoreGoogle google;

    @BeforeEach
    void prepara() {
        when(google.attivo()).thenReturn(true);
        when(google.clientId()).thenReturn("id-cliente-finto");
    }

    private void googleDice(String codice, String email, boolean verificata, String nome) {
        when(google.verifica(anyString())).thenReturn(new IdentitaGoogle(codice, email, verificata, nome));
    }

    private ResultActions accedi() throws Exception {
        return invia(post("/api/auth/google"), Map.of("credenziale", "biglietto"), null);
    }

    private ResultActions invia(MockHttpServletRequestBuilder r, Object corpo, Cookie cookie) throws Exception {
        r.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
        if (cookie != null) r.cookie(cookie);
        return mvc.perform(r);
    }

    private static Cookie sessione(ResultActions r) {
        return r.andReturn().getResponse().getCookie("SESSION");
    }

    private long conta(String email) {
        return jdbc.queryForObject("select count(*) from account where email = ?", Long.class, email);
    }

    @Test
    void laConfigurazioneDiceSeGoogleEAttivo() throws Exception {
        mvc.perform(get("/api/auth/google/config")).andExpect(jsonPath("$.clientId").value("id-cliente-finto"));
        when(google.attivo()).thenReturn(false);
        mvc.perform(get("/api/auth/google/config")).andExpect(status().isOk()).andExpect(jsonPath("$.clientId").doesNotExist());
    }

    @Test
    void primoAccessoCreaUnAccountIncompletoChePuSoloCompletarsi() throws Exception {
        googleDice("g-1", "nuovo.google@funder.test", true, "Gianna Google");
        ResultActions primo = accedi().andExpect(status().isOk())
                .andExpect(jsonPath("$.registrazioneCompletata").value(false))
                .andExpect(jsonPath("$.emailVerificata").value(true))
                .andExpect(jsonPath("$.haPassword").value(false))
                .andExpect(jsonPath("$.nome").value("Gianna Google"))
                .andExpect(jsonPath("$.username").doesNotExist());
        Cookie cookie = sessione(primo);
        assertThat(cookie).isNotNull();

        // "Chi sono?" sì, tutto il resto no
        mvc.perform(get("/api/me").cookie(cookie)).andExpect(status().isOk());
        mvc.perform(get("/api/eventi/seguiti").cookie(cookie)).andExpect(status().isForbidden());
        invia(patch("/api/me/profilo"), Map.of("username", "xx"), cookie).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/eventi").cookie(cookie)).andExpect(status().isForbidden());
        mvc.perform(get("/api/eventi")).andExpect(status().isOk()); // le cose pubbliche restano pubbliche

        // Completa la registrazione, con tutti i controlli della registrazione normale
        invia(post("/api/me/completa-registrazione"), Map.of("username", "admin", "dataNascita", "1990-01-01", "accettoTermini", true), cookie)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));
        invia(post("/api/me/completa-registrazione"), Map.of("username", "gianna.g", "dataNascita", LocalDate.now().minusYears(10).toString(), "accettoTermini", true), cookie)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("ETA_MINIMA"));
        invia(post("/api/me/completa-registrazione"), Map.of("username", "gianna.g", "dataNascita", "1990-01-01", "accettoTermini", false), cookie)
                .andExpect(status().isBadRequest());
        invia(post("/api/me/completa-registrazione"), Map.of("username", "Gianna.G", "dataNascita", "1990-01-01", "accettoTermini", true), cookie)
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("gianna.g"))
                .andExpect(jsonPath("$.registrazioneCompletata").value(true));
        // Subito dopo, la stessa sessione ha i permessi normali
        mvc.perform(get("/api/eventi/seguiti").cookie(cookie)).andExpect(status().isOk());
        // E non si può rifare
        invia(post("/api/me/completa-registrazione"), Map.of("username", "altro.nome", "dataNascita", "1990-01-01", "accettoTermini", true), cookie)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("REGISTRAZIONE_GIA_COMPLETATA"));
    }

    @Test
    void ilSecondoAccessoRitrovaLoStessoAccount() throws Exception {
        googleDice("g-2", "ritorno@funder.test", true, "Ri Torno");
        accedi().andExpect(status().isOk());
        accedi().andExpect(status().isOk());
        assertThat(conta("ritorno@funder.test")).isEqualTo(1);
        // Anche se Google cambiasse l'email, il codice di Google resta quello della stessa persona
        googleDice("g-2", "email.cambiata@funder.test", true, "Ri Torno");
        accedi().andExpect(status().isOk());
        assertThat(conta("email.cambiata@funder.test")).isZero();
    }

    @Test
    void unAccountEsistenteSiCollegaSenzaDoppioni() throws Exception {
        Account a = Account.nuovo("esiste@funder.test", "hash-di-mario", "esiste.gia", LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        a = accountRepository.saveAndFlush(a);
        googleDice("g-3", "esiste@funder.test", true, "Altro Nome");
        accedi().andExpect(status().isOk()).andExpect(jsonPath("$.id").value(a.getId()))
                .andExpect(jsonPath("$.username").value("esiste.gia")).andExpect(jsonPath("$.haPassword").value(true));
        assertThat(conta("esiste@funder.test")).isEqualTo(1);
    }

    @Test
    void unAccountConEmailNonConfermataPerdeLaPasswordQuandoGoogleLoReclama() throws Exception {
        Account a = Account.nuovo("preso@funder.test", "hash-dell-intruso", "intruso.qui", LocalDate.of(1990, 1, 1));
        accountRepository.saveAndFlush(a); // email NON verificata: poteva scriverla chiunque
        googleDice("g-4", "preso@funder.test", true, null);
        accedi().andExpect(status().isOk()).andExpect(jsonPath("$.haPassword").value(false))
                .andExpect(jsonPath("$.emailVerificata").value(true));
        // Il login con la password dell'intruso non funziona più
        invia(post("/api/auth/login"), Map.of("identificativo", "preso@funder.test", "password", "qualsiasi-cosa"), null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void googleNonConfermaLEmailOIlBigliettoENonValido() throws Exception {
        googleDice("g-5", "nonverificata@funder.test", false, "X");
        accedi().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codice").value("GOOGLE_EMAIL_NON_VERIFICATA"));
        assertThat(conta("nonverificata@funder.test")).isZero();

        when(google.verifica(anyString())).thenThrow(ErroreApplicazione.nonAutenticato("GOOGLE_NON_VALIDO", "no"));
        accedi().andExpect(status().isUnauthorized());
        invia(post("/api/auth/google"), Map.of("credenziale", ""), null).andExpect(status().isBadRequest());
        invia(post("/api/auth/google"), Map.of(), null).andExpect(status().isBadRequest());
    }

    @Test
    void unAccountSospesoNonEntraConGoogle() throws Exception {
        Account a = Account.nuovo("sospeso.g@funder.test", "hash", "sospeso.g", LocalDate.of(1990, 1, 1));
        a.setSospeso(true);
        accountRepository.saveAndFlush(a);
        googleDice("g-6", "sospeso.g@funder.test", true, "S");
        accedi().andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("ACCOUNT_SOSPESO"));
    }

    @Test
    void googleSpentoDa503() throws Exception {
        when(google.attivo()).thenReturn(false);
        when(google.verifica(anyString())).thenThrow(ErroreApplicazione.nonDisponibile("GOOGLE_NON_ATTIVO", "spento"));
        accedi().andExpect(status().isServiceUnavailable());
    }

    @Test
    void chiEntraConGoogleSenzaPasswordEliminaScrivendoELIMINA() throws Exception {
        googleDice("g-7", "elimina.g@funder.test", true, "E");
        Cookie cookie = sessione(accedi());
        invia(post("/api/me/completa-registrazione"), Map.of("username", "elimina.g", "dataNascita", "1990-01-01", "accettoTermini", true), cookie)
                .andExpect(status().isOk());
        invia(delete("/api/me"), Map.of("password", "qualsiasi"), cookie).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("CONFERMA_ERRATA"));
        invia(delete("/api/me"), Map.of("conferma", "elimina"), cookie).andExpect(status().isBadRequest());
        invia(delete("/api/me"), Map.of("conferma", "ELIMINA"), cookie).andExpect(status().isNoContent());
        assertThat(conta("elimina.g@funder.test")).isZero();
        // Sparisce anche il collegamento con Google
        assertThat(jdbc.queryForObject("select count(*) from accesso_esterno where codice_esterno = 'g-7'", Long.class)).isZero();
    }

    @Test
    void ancheChiNonHaFinitoLaRegistrazionePuEliminarsi() throws Exception {
        googleDice("g-8", "incompleto.g@funder.test", true, "I");
        Cookie cookie = sessione(accedi());
        invia(delete("/api/me"), Map.of("conferma", "ELIMINA"), cookie).andExpect(status().isNoContent());
        assertThat(conta("incompleto.g@funder.test")).isZero();
    }


    /** Il nome arriva da Google e lì è libero: «FUNder Assistenza» non si può usare nemmeno così. */
    @Test
    void ilNomeDiGoogleSegueLeStesseRegole() throws Exception {
        googleDice("g-nome", "finto.staff@funder.test", true, "FUNder\u200B Assistenza");
        accedi().andExpect(status().isOk()).andExpect(jsonPath("$.nome").doesNotExist());
        googleDice("g-nome2", "gina.nome@funder.test", true, "  Gina\u202E  Rossi ");
        accedi().andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Gina Rossi"));
    }
}
