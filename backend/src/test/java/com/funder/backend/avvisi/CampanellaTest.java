package com.funder.backend.avvisi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** La campanella per profilo e per evento, i popolari con il punteggio minimo e "ci vanno persone che segui". */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class CampanellaTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired AvvisiService avvisi;

    private Account account(String username) {
        Account a = accountRepository.saveAndFlush(
                Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1)));
        jdbc.update("update account set email_verificata = true where id = ?", a.getId());
        return a;
    }

    private static RequestPostProcessor come(Account a) {
        return user(String.valueOf(a.getId())).roles("UTENTE");
    }

    private long evento(long organizzatore, String titolo, String inizio) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte, chiedi_partecipazione)
                values (?, ?, %s, 'Sala', 'Via Roma 1', 45.46, 9.19, true, false) returning id""".formatted(inizio),
                Long.class, organizzatore, titolo);
    }

    // ── Profili ──

    @Test
    void seguireNonAvvisaFinchéNonAccendiLaCampanella() throws Exception {
        Account circolo = account("circolo.cp");
        Account anna = account("anna.cp");

        mvc.perform(post("/api/profili/circolo.cp/segui").with(come(anna)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cp").with(come(anna)))
                .andExpect(jsonPath("$.loSeguo").value(true))
                .andExpect(jsonPath("$.campanella").value(false));
        avvisi.nuoviEventi(circolo.getId(), List.of(evento(circolo.getId(), "Primo", "now() + interval '3 days'")));
        assertThat(avvisi.conta(anna.getId())).isZero();

        mvc.perform(put("/api/profili/circolo.cp/campanella").with(come(anna)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cp").with(come(anna))).andExpect(jsonPath("$.campanella").value(true));
        avvisi.nuoviEventi(circolo.getId(), List.of(evento(circolo.getId(), "Secondo", "now() + interval '4 days'")));
        assertThat(avvisi.conta(anna.getId())).isEqualTo(1);

        mvc.perform(delete("/api/profili/circolo.cp/campanella").with(come(anna)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cp").with(come(anna)))
                .andExpect(jsonPath("$.loSeguo").value(true))
                .andExpect(jsonPath("$.campanella").value(false));
    }

    @Test
    void accendereLaCampanellaFaAncheSeguireESmettereDiSeguireLaTogle() throws Exception {
        account("circolo.cs");
        Account luca = account("luca.cs");

        mvc.perform(put("/api/profili/circolo.cs/campanella").with(come(luca)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cs").with(come(luca)))
                .andExpect(jsonPath("$.loSeguo").value(true))
                .andExpect(jsonPath("$.campanella").value(true));

        mvc.perform(delete("/api/profili/circolo.cs/segui").with(come(luca)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cs").with(come(luca)))
                .andExpect(jsonPath("$.loSeguo").value(false))
                .andExpect(jsonPath("$.campanella").doesNotExist());
        // Seguendo di nuovo la campanella riparte spenta
        mvc.perform(post("/api/profili/circolo.cs/segui").with(come(luca)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/circolo.cs").with(come(luca))).andExpect(jsonPath("$.campanella").value(false));
    }

    @Test
    void campanellaDelProfiloRegole() throws Exception {
        Account io = account("io.cr");
        mvc.perform(put("/api/profili/io.cr/campanella").with(come(io)).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(put("/api/profili/nessuno.cr/campanella").with(come(io)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(put("/api/profili/io.cr/campanella").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/profili/io.cr")).andExpect(jsonPath("$.campanella").doesNotExist());
    }

    // ── Eventi ──

    @Test
    void campanellaDellEventoAccesaColCuoreESpegnibile() throws Exception {
        Account organizza = account("organizza.ce");
        Account cuore = account("cuore.ce");
        Account estraneo = account("estraneo.ce");
        Account iscritta = account("iscritta.ce");
        long id = evento(organizza.getId(), "Mercatino", "now() + interval '5 days'");
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", cuore.getId(), id);
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", iscritta.getId(), id);

        mvc.perform(get("/api/eventi/" + id + "/campanella").with(come(cuore)))
                .andExpect(jsonPath("$.attiva").value(true)).andExpect(jsonPath("$.iscritto").value(false));
        mvc.perform(get("/api/eventi/" + id + "/campanella").with(come(estraneo))).andExpect(jsonPath("$.attiva").value(false));

        // Chi ha il cuore la spegne, chi non c'entra la accende, l'iscritta la spegne ma resta avvisata
        mvc.perform(delete("/api/eventi/" + id + "/campanella").with(come(cuore)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attiva").value(false));
        mvc.perform(put("/api/eventi/" + id + "/campanella").with(come(estraneo)).with(csrf()))
                .andExpect(jsonPath("$.attiva").value(true));
        mvc.perform(delete("/api/eventi/" + id + "/campanella").with(come(iscritta)).with(csrf()))
                .andExpect(jsonPath("$.iscritto").value(true));

        avvisi.eventoCambiato(id, "ora è alle 18");
        assertThat(avvisi.conta(cuore.getId())).isZero();
        assertThat(avvisi.conta(estraneo.getId())).isEqualTo(1);
        assertThat(avvisi.conta(iscritta.getId())).isEqualTo(1);
        assertThat(avvisi.conta(organizza.getId())).isZero();

        avvisi.eventoCancellato(id);
        assertThat(avvisi.conta(estraneo.getId())).isEqualTo(2);
        assertThat(avvisi.conta(cuore.getId())).isZero();
    }

    @Test
    void campanellaDellEventoRegole() throws Exception {
        Account organizza = account("organizza.cg");
        Account anna = account("anna.cg");
        long id = evento(organizza.getId(), "Festa", "now() + interval '5 days'");
        mvc.perform(put("/api/eventi/" + id + "/campanella").with(come(organizza)).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(put("/api/eventi/999999999/campanella").with(come(anna)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/eventi/" + id + "/campanella")).andExpect(status().isUnauthorized());
        jdbc.update("update evento set visibile = false where id = ?", id);
        mvc.perform(put("/api/eventi/" + id + "/campanella").with(come(anna)).with(csrf())).andExpect(status().isNotFound());
    }

    // ── Popolari ──

    @Test
    void popolariSoloConAbbastanzaPunti() throws Exception {
        Account organizza = account("organizza.po");
        long senzaPunti = evento(organizza.getId(), "Niente", "now() + interval '1 day'");
        long conCuori = evento(organizza.getId(), "Tre cuori", "now() + interval '2 days'");
        long conVisite = evento(organizza.getId(), "Tante visite", "now() + interval '3 days'");
        long lontano = evento(organizza.getId(), "Tra un mese", "now() + interval '30 days'");
        for (int i = 0; i < 3; i++) {
            Account a = account("fan" + i + ".po");
            jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", a.getId(), conCuori);
            jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", a.getId(), lontano);
        }
        jdbc.update("update evento set visite = 40 where id = ?", conVisite);

        String risposta = mvc.perform(get("/api/eventi/popolari")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(risposta).contains("\"id\":" + conVisite + ",", "\"id\":" + conCuori + ",")
                .doesNotContain("\"id\":" + senzaPunti + ",", "\"id\":" + lontano + ",");
        assertThat(risposta.indexOf("\"id\":" + conVisite + ",")).isLessThan(risposta.indexOf("\"id\":" + conCuori + ","));
    }

    // ── Ci vanno persone che segui ──

    @Test
    void ciVannoPersoneCheSegui() throws Exception {
        Account organizza = account("organizza.sv");
        Account io = account("io.sv");
        Account marta = account("marta.sv");     // la seguo, ci va, si mostra
        Account piero = account("piero.sv");     // la seguo, iscritto, non si mostra
        Account gino = account("gino.sv");       // non lo seguo, ci va, si mostra
        long id = evento(organizza.getId(), "Concerto", "now() + interval '2 days'");
        long finito = evento(organizza.getId(), "Ieri", "now() - interval '2 days'");
        jdbc.update("insert into segue (seguace_id, seguito_id) values (?, ?), (?, ?)", io.getId(), marta.getId(), io.getId(), piero.getId());
        jdbc.update("update account set mostra_partecipazioni = true where id in (?, ?)", marta.getId(), gino.getId());
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI'), (?, ?, 'SI'), (?, ?, 'SI')",
                marta.getId(), id, gino.getId(), id, marta.getId(), finito);
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", piero.getId(), id);

        mvc.perform(get("/api/eventi/" + id + "/chi-ci-va").with(come(io)))
                .andExpect(jsonPath("$.seguiti.length()").value(1))
                .andExpect(jsonPath("$.seguiti[0].username").value("marta.sv"));
        mvc.perform(get("/api/eventi/" + id + "/chi-ci-va")).andExpect(jsonPath("$.seguiti.length()").value(0));

        mvc.perform(get("/api/me/seguiti-ci-vanno").with(come(io)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + id + "'].length()").value(1))
                .andExpect(jsonPath("$['" + id + "'][0].username").value("marta.sv"))
                .andExpect(jsonPath("$['" + finito + "']").doesNotExist());
        mvc.perform(get("/api/me/seguiti-ci-vanno")).andExpect(status().isUnauthorized());
    }
}
