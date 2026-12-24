package com.funder.backend.assistenza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Segnalare un commento o una recensione; l'admin li vede tra le segnalazioni e li può togliere. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class SegnalazioniContenutiTest {

    private static final String CORPO = "{\"motivo\":\"Offensivo o volgare\",\"dettagli\":\"Insulti\"}";

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Account account(String username) {
        return accountRepository.saveAndFlush(
                Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1)));
    }

    private Account admin(String username) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setRuolo(Ruolo.ADMIN);
        return accountRepository.saveAndFlush(a);
    }

    private static RequestPostProcessor come(Account a) {
        return user(String.valueOf(a.getId())).roles("UTENTE");
    }

    private static RequestPostProcessor admin(Account a) {
        return user(String.valueOf(a.getId())).roles("ADMIN");
    }

    private int segnala(String indirizzo, RequestPostProcessor chi, String corpo) throws Exception {
        return mvc.perform(post(indirizzo).with(chi).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andReturn().getResponse().getStatus();
    }

    private long contaNotifiche(Account a, String testo) {
        return jdbc.queryForObject("select count(*) from notifica where account_id = ? and testo like ?", Long.class,
                a.getId(), testo + "%");
    }

    @Test
    void commentoSegnalatoETolto() throws Exception {
        Account organizza = account("organizza.sc");
        Account autore = account("autore.sc");
        Account vede = account("vede.sc");
        Account capo = admin("capo.sc");
        long evento = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte, chiedi_partecipazione)
                values (?, 'Sagra', now() + interval '2 days', 'Piazza', 'Via 1', 45, 9, false, false) returning id""",
                Long.class, organizza.getId());
        long commento = jdbc.queryForObject("insert into domanda (evento_id, account_id, testo) values (?, ?, 'Che schifo') returning id",
                Long.class, evento, autore.getId());
        String indirizzo = "/api/eventi/" + evento + "/domande/" + commento + "/segnalazioni";

        // Senza account no; motivo sbagliato no; il proprio commento no
        assertThat(mvc.perform(post(indirizzo).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(segnala(indirizzo, come(vede), "{\"motivo\":\"Truffa o spam\"}")).isEqualTo(400);
        assertThat(segnala(indirizzo, come(autore), CORPO)).isEqualTo(400);
        // Due volte: resta una sola. Segnalare anche l'evento è un'altra segnalazione.
        assertThat(segnala(indirizzo, come(vede), CORPO)).isEqualTo(201);
        assertThat(segnala(indirizzo, come(vede), CORPO)).isEqualTo(201);
        assertThat(segnala("/api/eventi/" + evento + "/segnalazioni", come(vede), "{\"motivo\":\"Truffa o spam\"}")).isEqualTo(201);
        assertThat(jdbc.queryForObject("select count(*) from segnalazione where evento_id = ?", Long.class, evento)).isEqualTo(2);
        assertThat(segnala("/api/eventi/" + evento + "/domande/999999/segnalazioni", come(vede), CORPO)).isEqualTo(404);

        // L'admin la vede con il testo e chi l'ha scritto
        long id = jdbc.queryForObject("select id from segnalazione where domanda_id = ?", Long.class, commento);
        mvc.perform(get("/api/admin/segnalazioni").with(admin(capo)))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].tipo").value(hasItem("COMMENTO")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].contenuto").value(hasItem("Che schifo")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].autore").value(hasItem("autore.sc")));
        mvc.perform(delete("/api/admin/segnalazioni/" + id + "/contenuto").with(come(vede)).with(csrf())).andExpect(status().isForbidden());

        // Lo toglie: il commento sparisce con la sua segnalazione, l'autore riceve un avviso; la segnalazione dell'evento resta
        mvc.perform(delete("/api/admin/segnalazioni/" + id + "/contenuto").with(admin(capo)).with(csrf())).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from domanda where id = ?", Long.class, commento)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from segnalazione where evento_id = ?", Long.class, evento)).isEqualTo(1);
        assertThat(contaNotifiche(autore, "Il tuo commento su «Sagra» è stato tolto")).isEqualTo(1);
        // Sulla segnalazione dell'evento non c'è niente da togliere
        long dellEvento = jdbc.queryForObject("select id from segnalazione where evento_id = ?", Long.class, evento);
        mvc.perform(delete("/api/admin/segnalazioni/" + dellEvento + "/contenuto").with(admin(capo)).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void recensioneSegnalataETolta() throws Exception {
        Account organizza = account("organizza.sr");
        Account autore = account("autore.sr");
        Account capo = admin("capo.sr");
        long evento = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, fine, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte, chiedi_partecipazione)
                values (?, 'Cena', now() - interval '2 days', now() - interval '2 days' + interval '2 hours', 'Osteria', 'Via 2', 45, 9, false, false) returning id""",
                Long.class, organizza.getId());
        jdbc.update("insert into recensione (evento_id, account_id, voto, testo) values (?, ?, 1, 'Tutto falso')", evento, autore.getId());
        String indirizzo = "/api/eventi/" + evento + "/recensioni/autore.sr/segnalazioni";

        // Chi organizza non la può cancellare, ma la può segnalare; l'autore no
        assertThat(segnala(indirizzo, come(autore), CORPO)).isEqualTo(400);
        assertThat(segnala(indirizzo, come(organizza), "{\"motivo\":\"Falso o fuorviante\"}")).isEqualTo(201);
        assertThat(segnala("/api/eventi/" + evento + "/recensioni/nessuno.sr/segnalazioni", come(organizza), CORPO)).isEqualTo(404);

        long id = jdbc.queryForObject("select id from segnalazione where recensione_di = ?", Long.class, autore.getId());
        mvc.perform(get("/api/admin/segnalazioni").with(admin(capo)))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].tipo").value(hasItem("RECENSIONE")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].voto").value(hasItem(1)));
        mvc.perform(delete("/api/admin/segnalazioni/" + id + "/contenuto").with(admin(capo)).with(csrf())).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from recensione where evento_id = ?", Long.class, evento)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from segnalazione where evento_id = ?", Long.class, evento)).isZero();
        assertThat(contaNotifiche(autore, "La tua recensione di «Cena» è stata tolta")).isEqualTo(1);
    }
}
