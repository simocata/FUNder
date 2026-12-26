package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.recensioni.RecensioniService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Tutto il sito deve essere d'accordo su quando un evento è finito: la fine, o 6 ore dopo l'inizio se manca. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class FineEventoTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired RecensioniService recensioni;

    private void controlla(String nome, String inizio, String fine, boolean finito) throws Exception {
        Account chi = accountRepository.saveAndFlush(Account.nuovo(nome + "@funder.test", "hash", nome, LocalDate.of(1990, 1, 1)));
        Account fan = accountRepository.saveAndFlush(Account.nuovo(nome + "f@funder.test", "hash", nome + "f", LocalDate.of(1990, 1, 1)));
        long id = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, fine, luogo, indirizzo, latitudine, longitudine, chiedi_partecipazione)
                values (?, ?, %s, %s, 'Sala', 'Via Roma 1', 45.46, 9.19, true) returning id""".formatted(inizio, fine), Long.class, chi.getId(), nome);
        jdbc.update("update account set email_verificata = true where id = ?", fan.getId()); // solo chi l'ha confermata recensisce
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", fan.getId(), id);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI')", fan.getId(), id);
        int inArrivo = finito ? 0 : 1;
        int passati = finito ? 1 : 0;

        mvc.perform(get("/api/eventi").param("q", nome)).andExpect(jsonPath("$.contenuto", hasSize(inArrivo)));
        mvc.perform(get("/api/eventi").param("q", nome).param("lat", "45.46").param("lng", "9.19"))
                .andExpect(jsonPath("$.contenuto", hasSize(inArrivo)));
        mvc.perform(get("/api/profili/" + nome + "/eventi")).andExpect(jsonPath("$.contenuto", hasSize(inArrivo)));
        mvc.perform(get("/api/profili/" + nome + "/passati")).andExpect(jsonPath("$.contenuto", hasSize(passati)));
        mvc.perform(get("/api/eventi/" + id + "/recensioni")).andExpect(jsonPath("$.finito").value(finito));
        mvc.perform(get("/api/me/dashboard").with(user(String.valueOf(chi.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.eventi[0].finito").value(finito));
        assertThat(eventoRepository.contaAttivi(chi.getId(), java.time.Instant.now())).isEqualTo(inArrivo);
        recensioni.avvisaFineEvento();
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Integer.class, fan.getId())).isEqualTo(passati);
        // Il conto fatto in Java (serve prima di salvare) è lo stesso del database
        assertThat(eventoRepository.findById(id).orElseThrow().getTermine())
                .isEqualTo(jdbc.queryForObject("select termine from evento where id = ?", java.sql.Timestamp.class, id).toInstant());
    }

    @Test
    void senzaOraDiFineDuraSeiOre() throws Exception {
        controlla("iniziato.ora", "now() - interval '1 hour'", "null", false);
        controlla("quasi.finito", "now() - interval '5 hours 50 minutes'", "null", false);
        controlla("finito.senza", "now() - interval '6 hours 10 minutes'", "null", true);
    }

    @Test
    void conLOraDiFineContaQuella() throws Exception {
        controlla("lungo.ancora", "now() - interval '2 days'", "now() + interval '1 hour'", false);
        controlla("corto.finito", "now() - interval '1 hour'", "now() - interval '5 minutes'", true);
    }
}
