package com.funder.backend.domande;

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

/** Commenti (e domande) sotto l'evento e preferiti divisi tra "in arrivo" e "già passati". */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class DomandeTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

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
                values (?, ?, %s, 'Sala', 'Via Roma 1', 45.46, 9.19, false, false) returning id""".formatted(inizio),
                Long.class, organizzatore, titolo);
    }

    private static String json(String testo) {
        return "{\"testo\":\"" + testo + "\"}";
    }

    private long notifiche(Account a) {
        return jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, a.getId());
    }

    @Test
    void chiediRispondiETuttiLeggono() throws Exception {
        Account organizza = account("organizza.dq");
        Account anna = account("anna.dq");
        long id = evento(organizza.getId(), "Concerto", "now() + interval '3 days'");

        mvc.perform(post("/api/eventi/" + id + "/domande").with(come(anna)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("C'è parcheggio?")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elenco[0].testo").value("C'è parcheggio?"))
                .andExpect(jsonPath("$.elenco[0].autore.username").value("anna.dq"))
                .andExpect(jsonPath("$.elenco[0].mia").value(true))
                .andExpect(jsonPath("$.puoiChiedere").value(true))
                .andExpect(jsonPath("$.puoiRispondere").value(false));
        assertThat(notifiche(organizza)).isEqualTo(1);
        long domanda = jdbc.queryForObject("select id from domanda where evento_id = ?", Long.class, id);

        mvc.perform(put("/api/eventi/" + id + "/domande/" + domanda + "/risposta").with(come(organizza)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("Sì, in via Roma")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elenco[0].risposta").value("Sì, in via Roma"))
                .andExpect(jsonPath("$.puoiRispondere").value(true))
                .andExpect(jsonPath("$.puoiChiedere").value(false));
        assertThat(notifiche(anna)).isEqualTo(1);
        // Correggere la risposta non manda un secondo avviso
        mvc.perform(put("/api/eventi/" + id + "/domande/" + domanda + "/risposta").with(come(organizza)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("Sì, gratis in via Roma")))
                .andExpect(status().isOk());
        assertThat(notifiche(anna)).isEqualTo(1);

        // Senza account si legge, ma non si chiede
        mvc.perform(get("/api/eventi/" + id + "/domande"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elenco[0].risposta").value("Sì, gratis in via Roma"))
                .andExpect(jsonPath("$.elenco[0].mia").value(false))
                .andExpect(jsonPath("$.elenco[0].puoiCancellare").value(false))
                .andExpect(jsonPath("$.puoiChiedere").value(false));
        mvc.perform(post("/api/eventi/" + id + "/domande").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json("Ciao?"))).andExpect(status().isUnauthorized());
    }

    @Test
    void regole() throws Exception {
        Account organizza = account("organizza.dr");
        Account luca = account("luca.dr");
        Account altro = account("altro.dr");
        long id = evento(organizza.getId(), "Mercato", "now() + interval '3 days'");
        String url = "/api/eventi/" + id + "/domande";

        // Chi organizza non chiede, testo troppo corto no
        mvc.perform(post(url).with(come(organizza)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("Ehi?")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("a")))
                .andExpect(status().isBadRequest());

        // Al massimo 10 commenti a testa sullo stesso evento
        for (int i = 1; i <= 10; i++) {
            mvc.perform(post(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("Commento " + i)))
                    .andExpect(status().isOk());
        }
        mvc.perform(post(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("Commento 11")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("TROPPI_COMMENTI"));

        long domanda = jdbc.queryForObject("select min(id) from domanda where evento_id = ?", Long.class, id);
        // Risponde solo chi organizza; cancella solo chi l'ha scritta (o chi organizza)
        mvc.perform(put(url + "/" + domanda + "/risposta").with(come(altro)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json("No"))).andExpect(status().isForbidden());
        mvc.perform(delete(url + "/" + domanda).with(come(altro)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete(url + "/" + domanda).with(come(luca)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elenco.length()").value(9));
        long seconda = jdbc.queryForObject("select min(id) from domanda where evento_id = ?", Long.class, id);
        mvc.perform(delete(url + "/" + seconda).with(come(organizza)).with(csrf())).andExpect(status().isOk());
        mvc.perform(delete(url + "/" + seconda).with(come(organizza)).with(csrf())).andExpect(status().isNotFound());

        // Tolto da chi organizza: chi l'aveva scritto riceve un avviso (per il primo no, l'ha cancellato da solo)
        assertThat(jdbc.queryForList("select testo from notifica where account_id = ?", String.class, luca.getId()))
                .containsExactly("Chi organizza «Mercato» ha tolto il tuo commento: Commento 2");

        // A evento finito si può ancora commentare
        long finito = evento(organizza.getId(), "Ieri", "now() - interval '1 day'");
        mvc.perform(post("/api/eventi/" + finito + "/domande").with(come(luca)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("Che bella serata!")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puoiChiedere").value(true));

        // Evento nascosto: per gli altri non esiste
        jdbc.update("update evento set visibile = false where id = ?", id);
        mvc.perform(get(url).with(come(luca))).andExpect(status().isNotFound());
        mvc.perform(get(url).with(come(organizza))).andExpect(status().isOk());
        mvc.perform(get("/api/eventi/999999/domande")).andExpect(status().isNotFound());
    }

    @Test
    void preferitiInArrivoEGiàPassati() throws Exception {
        Account organizza = account("organizza.dp");
        Account sara = account("sara.dp");
        long domani = evento(organizza.getId(), "Domani", "now() + interval '1 day'");
        long dopodomani = evento(organizza.getId(), "Dopodomani", "now() + interval '2 days'");
        long ieri = evento(organizza.getId(), "Ieri", "now() - interval '1 day'");
        long settimanaScorsa = evento(organizza.getId(), "Settimana scorsa", "now() - interval '7 days'");
        // Iniziato da un'ora e finisce tra un'ora: è ancora "in arrivo"
        long inCorso = evento(organizza.getId(), "In corso", "now() - interval '1 hour'");
        jdbc.update("update evento set fine = now() + interval '1 hour' where id = ?", inCorso);
        for (long id : new long[] {domani, dopodomani, ieri, settimanaScorsa, inCorso}) {
            jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", sara.getId(), id);
        }

        mvc.perform(get("/api/me/preferiti").with(come(sara)))
                .andExpect(jsonPath("$.totaleElementi").value(3))
                .andExpect(jsonPath("$.contenuto[0].titolo").value("In corso"))
                .andExpect(jsonPath("$.contenuto[1].titolo").value("Domani"))
                .andExpect(jsonPath("$.contenuto[2].titolo").value("Dopodomani"));
        mvc.perform(get("/api/me/preferiti?quando=passati").with(come(sara)))
                .andExpect(jsonPath("$.totaleElementi").value(2))
                .andExpect(jsonPath("$.contenuto[0].titolo").value("Ieri"))
                .andExpect(jsonPath("$.contenuto[1].titolo").value("Settimana scorsa"));
    }

    @Test
    void senzaEmailConfermataNonSiCommenta() throws Exception {
        Account organizza = account("organizza.de");
        Account nuovo = account("nuovo.de");
        jdbc.update("update account set email_verificata = false where id = ?", nuovo.getId());
        long id = evento(organizza.getId(), "Concerto", "now() + interval '3 days'");
        mvc.perform(post("/api/eventi/" + id + "/domande").with(come(nuovo)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("C'è parcheggio?")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("EMAIL_NON_VERIFICATA"));
        assertThat(notifiche(organizza)).isZero();
    }

    /** Due clic, o la connessione lenta: lo stesso commento resta uno solo. */
    @Test
    void loStessoCommentoNonSiRipeteSubito() throws Exception {
        Account organizza = account("organizza.dd");
        Account anna = account("anna.dd");
        Account luca = account("luca.dd");
        long id = evento(organizza.getId(), "Concerto", "now() + interval '3 days'");
        String url = "/api/eventi/" + id + "/domande";
        mvc.perform(post(url).with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("C'è parcheggio?")))
                .andExpect(status().isOk());
        mvc.perform(post(url).with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("  c'è PARCHEGGIO? ")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("COMMENTO_DOPPIO"));
        assertThat(notifiche(organizza)).isEqualTo(1);
        // Un altro lo può chiedere, e dopo un po' anche lei
        mvc.perform(post(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("C'è parcheggio?")))
                .andExpect(status().isOk());
        jdbc.update("update domanda set creata_il = creata_il - interval '11 minutes' where evento_id = ?", id);
        mvc.perform(post(url).with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("C'è parcheggio?")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.elenco.length()").value(3));
    }
}
