package com.funder.backend.assistenza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.account.Ruolo;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class AssistenzaTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void messaggioDelVisitatoreERispostaDellAdmin() throws Exception {
        mvc.perform(post("/api/assistenza").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"non-valida\",\"oggetto\":\"Ciao\",\"testo\":\"Aiuto\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/assistenza").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vera@funder.test\",\"oggetto\":\"Prova assistenza\",\"testo\":\"Aiuto\"}"))
                .andExpect(status().isCreated());
        long id = jdbc.queryForObject("select max(id) from messaggio_assistenza", Long.class);
        String risposta = "{\"testo\":\"Eccoci\"}";
        Account utente = accountRepository.saveAndFlush(
                Account.nuovo("utente.a@funder.test", "hash", "utente.a", LocalDate.of(1990, 1, 1)));
        Account capo = Account.nuovo("capo.a@funder.test", "hash", "capo.a", LocalDate.of(1990, 1, 1));
        capo.setRuolo(Ruolo.ADMIN);
        accountRepository.saveAndFlush(capo);

        // Solo l'admin legge e risponde
        mvc.perform(get("/api/admin/messaggi").with(user(String.valueOf(utente.getId())).roles("UTENTE"))).andExpect(status().isForbidden());
        for (int atteso : new int[] {204, 409}) {
            mvc.perform(post("/api/admin/messaggi/" + id + "/risposta").with(user(String.valueOf(capo.getId())).roles("ADMIN")).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(risposta)).andExpect(status().is(atteso));
        }
        mvc.perform(get("/api/admin/statistiche?giorni=7").with(user(String.valueOf(capo.getId())).roles("ADMIN")))
                .andExpect(jsonPath("$.serie.length()").value(7)).andExpect(jsonPath("$.precedente.utenti").isNumber());
        mvc.perform(get("/api/admin/riepilogo").with(user(String.valueOf(capo.getId())).roles("ADMIN"))).andExpect(jsonPath("$.utenti").isNumber());
    }

    @Test
    void segnalazioneDiUnEvento() throws Exception {
        Account chi = accountRepository.saveAndFlush(
                Account.nuovo("segnala@funder.test", "hash", "segnala.prova", LocalDate.of(1990, 1, 1)));
        long evento = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine)
                values (?, 'Da segnalare', now() + interval '1 day', 'Qui', 'Lì', 45, 9) returning id""",
                Long.class, chi.getId());
        var comeLui = user(String.valueOf(chi.getId())).roles("UTENTE");
        String corpo = "{\"motivo\":\"Truffa o spam\",\"dettagli\":\"Sembra falso\"}";

        mvc.perform(post("/api/eventi/" + evento + "/segnalazioni").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(corpo)).andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) { // due volte: resta una sola
            mvc.perform(post("/api/eventi/" + evento + "/segnalazioni").with(comeLui).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isCreated());
        }
        assertThat(jdbc.queryForObject("select count(*) from segnalazione where evento_id = ?", Long.class, evento))
                .isEqualTo(1);
    }
}
