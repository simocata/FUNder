package com.funder.backend.dashboard;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class DashboardTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Account account(String username) {
        return accountRepository.saveAndFlush(Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1)));
    }

    private long evento(long organizzatore, String titolo) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, chiedi_partecipazione)
                values (?, ?, now() + interval '2 days', 'Bar', 'Via Roma 1', 45.46, 9.19, true) returning id""",
                Long.class, organizzatore, titolo);
    }

    @Test
    void ognunoVedeSoloIPropriNumeri() throws Exception {
        Account io = account("organizza.d");
        Account altro = account("altro.d");
        Account fan = account("fan.d");
        long mio = evento(io.getId(), "Mio");
        long loro = evento(altro.getId(), "Loro");
        jdbc.update("insert into visita_giorno (evento_id, giorno, conteggio) values (?, (now() at time zone 'Europe/Rome')::date, 5), (?, (now() at time zone 'Europe/Rome')::date, 9)", mio, loro);
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?), (?, ?)", fan.getId(), mio, fan.getId(), loro);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI'), (?, ?, 'SI')", fan.getId(), mio, fan.getId(), loro);

        mvc.perform(get("/api/me/dashboard").with(user(String.valueOf(io.getId())).roles("UTENTE")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serie.length()").value(30))
                .andExpect(jsonPath("$.serie[29].visite").value(5)).andExpect(jsonPath("$.serie[29].cuori").value(1))
                .andExpect(jsonPath("$.serie[29].vanno").value(1))
                .andExpect(jsonPath("$.eventi.length()").value(1)).andExpect(jsonPath("$.eventi[0].titolo").value("Mio"))
                .andExpect(jsonPath("$.eventi[0].vanno").value(1)).andExpect(jsonPath("$.eventi[0].visiteNelPeriodo").value(5));
        mvc.perform(get("/api/me/dashboard?giorni=7").with(user(String.valueOf(io.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.serie.length()").value(7));
        mvc.perform(get("/api/me/dashboard")).andExpect(status().isUnauthorized());
    }
}
