package com.funder.backend.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.account.Ruolo;
import com.funder.backend.evento.Evento;
import com.funder.backend.evento.EventoRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Gli strumenti dell'admin: eventi, utenti, categorie, e il blocco per chi non è admin. */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class AdminTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired JdbcTemplate jdbc;

    Account admin;
    Account mario;
    Evento evento;

    @BeforeEach
    void prepara() {
        admin = account("capo.admin", Ruolo.ADMIN);
        mario = account("mario.admin", Ruolo.UTENTE);
        evento = new Evento(mario);
        evento.setTitolo("Sagra");
        evento.setLuogo("l");
        evento.setIndirizzo("i");
        evento.setInizio(Instant.now().plus(2, ChronoUnit.DAYS));
        eventoRepository.saveAndFlush(evento);
    }

    private Account account(String username, Ruolo ruolo) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        a.setRuolo(ruolo);
        return accountRepository.saveAndFlush(a);
    }

    private RequestPostProcessor come(Account a) {
        return user(String.valueOf(a.getId())).roles(a.getRuolo().name());
    }

    private ResultActions invia(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder r, Account chi,
                                Object corpo) throws Exception {
        return mvc.perform(r.with(come(chi)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corpo)));
    }

    // ── Chi non è admin resta fuori ──

    @Test
    void chiNonEAdminNonEntra() throws Exception {
        mvc.perform(get("/api/admin/eventi")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/eventi").with(come(mario))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/utenti").with(come(mario))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/categorie").with(come(mario))).andExpect(status().isForbidden());
        invia(patch("/api/admin/eventi/" + evento.getId() + "/visibilita"), mario, Map.of("visibile", false))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/eventi/" + evento.getId()).with(come(mario)).with(csrf())).andExpect(status().isForbidden());
        invia(patch("/api/admin/utenti/" + admin.getId() + "/sospensione"), mario, Map.of("sospeso", true))
                .andExpect(status().isForbidden());
        assertThat(eventoRepository.existsById(evento.getId())).isTrue();
    }

    // ── Eventi ──

    @Test
    void nascondereUnEventoLoTogliDaElenchiEDettaglio() throws Exception {
        invia(patch("/api/admin/eventi/" + evento.getId() + "/visibilita"), admin, Map.of("visibile", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.visibile").value(false));

        // Sparisce per tutti gli altri...
        JsonNode elenco = json.readTree(mvc.perform(get("/api/eventi").param("q", "Sagra")).andReturn().getResponse().getContentAsString());
        assertThat(elenco.get("contenuto").findValuesAsText("titolo")).doesNotContain("Sagra");
        mvc.perform(get("/api/eventi/" + evento.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/api/eventi/" + evento.getId()).with(come(account("altro.admin", Ruolo.UTENTE)))).andExpect(status().isNotFound());
        // ...ma l'organizzatore e l'admin lo vedono ancora
        mvc.perform(get("/api/eventi/" + evento.getId()).with(come(mario))).andExpect(status().isOk());
        mvc.perform(get("/api/eventi/" + evento.getId()).with(come(admin))).andExpect(status().isOk());
        // L'elenco dell'admin li contiene tutti
        JsonNode tutti = json.readTree(mvc.perform(get("/api/admin/eventi").with(come(admin))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(tutti.get("contenuto").findValuesAsText("titolo")).contains("Sagra");

        // E si può rimostrare
        invia(patch("/api/admin/eventi/" + evento.getId() + "/visibilita"), admin, Map.of("visibile", true)).andExpect(status().isOk());
        mvc.perform(get("/api/eventi/" + evento.getId())).andExpect(status().isOk());
    }

    /** Chi si era iscritto non deve presentarsi a un evento che sul sito non c'è più. */
    @Test
    void sospendendoChiOrganizzaChiCiVolevaAndareVieneAvvisato() throws Exception {
        Account iscritta = account("iscritta.admin", Ruolo.UTENTE);
        Account cuore = account("cuore.admin", Ruolo.UTENTE);
        Account estraneo = account("estraneo.admin", Ruolo.UTENTE);
        long finito = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte)
                values (?, 'Vecchia', now() - interval '3 days', 'l', 'i', 45, 9, true) returning id""", Long.class, mario.getId());
        for (long id : new long[] {evento.getId(), finito}) {
            jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", iscritta.getId(), id);
        }
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", cuore.getId(), evento.getId());
        String sospensione = "/api/admin/utenti/" + mario.getId() + "/sospensione";

        invia(patch(sospensione), admin, Map.of("sospeso", true)).andExpect(status().isOk());
        invia(patch(sospensione), admin, Map.of("sospeso", true)).andExpect(status().isOk()); // di nuovo: niente doppioni
        for (Account a : new Account[] {iscritta, cuore}) {
            assertThat(avvisiDi(a)).singleElement().asString().startsWith("«Sagra» di ")
                    .contains("non è più su FUNder").doesNotContain("sospes");
        }
        assertThat(avvisiDi(estraneo)).isEmpty();

        invia(patch(sospensione), admin, Map.of("sospeso", false)).andExpect(status().isOk());
        assertThat(avvisiDi(iscritta)).hasSize(2).last().asString().contains("è di nuovo su FUNder");
        assertThat(avvisiDi(mario)).isEmpty();
    }

    private List<String> avvisiDi(Account a) {
        return jdbc.queryForList("select testo from notifica where account_id = ? order by id", String.class, a.getId());
    }

    @Test
    void lAdminCancellaQualsiasiEvento() throws Exception {
        mvc.perform(delete("/api/admin/eventi/" + evento.getId()).with(come(admin)).with(csrf())).andExpect(status().isNoContent());
        assertThat(eventoRepository.existsById(evento.getId())).isFalse();
        mvc.perform(delete("/api/admin/eventi/" + evento.getId()).with(come(admin)).with(csrf())).andExpect(status().isNotFound());
        invia(patch("/api/admin/eventi/999999999/visibilita"), admin, Map.of("visibile", false)).andExpect(status().isNotFound());
    }

    @Test
    void valoreMancanteEBadRequest() throws Exception {
        Evento altro = new Evento(mario);
        altro.setTitolo("x"); altro.setLuogo("l"); altro.setIndirizzo("i"); altro.setInizio(Instant.now().plus(1, ChronoUnit.DAYS));
        eventoRepository.saveAndFlush(altro);
        invia(patch("/api/admin/eventi/" + altro.getId() + "/visibilita"), admin, Map.of()).andExpect(status().isBadRequest());
        invia(patch("/api/admin/utenti/" + mario.getId() + "/sospensione"), admin, Map.of()).andExpect(status().isBadRequest());
    }

    // ── Utenti ──

    @Test
    void elencoUtentiConRicerca() throws Exception {
        JsonNode tutti = json.readTree(mvc.perform(get("/api/admin/utenti").param("q", "mario.admin").with(come(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(tutti.get("contenuto").findValuesAsText("username")).containsExactly("mario.admin");
        assertThat(tutti.get("contenuto").get(0).has("passwordHash")).isFalse();
        assertThat(tutti.get("contenuto").get(0).has("dataNascita")).isFalse();
        // Ricerca per email, e i simboli % e _ non fanno da "jolly"
        mvc.perform(get("/api/admin/utenti").param("q", "MARIO.ADMIN@funder").with(come(admin)))
                .andExpect(jsonPath("$.totaleElementi").value(1));
        mvc.perform(get("/api/admin/utenti").param("q", "%").with(come(admin))).andExpect(jsonPath("$.totaleElementi").value(0));
    }

    @Test
    void laSpuntaLaMetteSoloLAdmin() throws Exception {
        invia(patch("/api/admin/utenti/" + mario.getId() + "/verificato"), mario, Map.of("verificato", true))
                .andExpect(status().isForbidden());
        invia(patch("/api/admin/utenti/" + mario.getId() + "/verificato"), admin, Map.of()).andExpect(status().isBadRequest());
        invia(patch("/api/admin/utenti/" + mario.getId() + "/verificato"), admin, Map.of("verificato", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.verificato").value(true));
        mvc.perform(get("/api/profili/mario.admin")).andExpect(jsonPath("$.verificato").value(true));
        invia(patch("/api/admin/utenti/" + mario.getId() + "/verificato"), admin, Map.of("verificato", false))
                .andExpect(jsonPath("$.verificato").value(false));
    }

    @Test
    void sospendereBloccaLAccountERiattivarloLoRiapre() throws Exception {
        invia(patch("/api/admin/utenti/" + mario.getId() + "/sospensione"), admin, Map.of("sospeso", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sospeso").value(true));
        assertThat(accountRepository.findById(mario.getId()).orElseThrow().isSospeso()).isTrue();
        // Un account sospeso non ha più un profilo pubblico
        mvc.perform(get("/api/profili/mario.admin")).andExpect(status().isNotFound());
        invia(patch("/api/admin/utenti/" + mario.getId() + "/sospensione"), admin, Map.of("sospeso", false))
                .andExpect(jsonPath("$.sospeso").value(false));
        mvc.perform(get("/api/profili/mario.admin")).andExpect(status().isOk());
    }

    @Test
    void unAdminNonSiSospendeNeSospendeGliAltriAdmin() throws Exception {
        Account secondo = account("secondo.admin", Ruolo.ADMIN);
        invia(patch("/api/admin/utenti/" + admin.getId() + "/sospensione"), admin, Map.of("sospeso", true))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("SOSPENSIONE_NON_CONSENTITA"));
        invia(patch("/api/admin/utenti/" + secondo.getId() + "/sospensione"), admin, Map.of("sospeso", true))
                .andExpect(status().isForbidden());
        invia(patch("/api/admin/utenti/999999999/sospensione"), admin, Map.of("sospeso", true)).andExpect(status().isNotFound());
    }

    // ── Categorie ──

    @Test
    void siCreaUnaCategoriaConLoSlugAutomatico() throws Exception {
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "  Cibo & Vino è bello "))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.slug").value("cibo-vino-e-bello"))
                .andExpect(jsonPath("$.attiva").value(true));
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "cibo & vino è BELLO")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("CATEGORIA_ESISTENTE"));
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "Musica")).andExpect(status().isConflict());
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "!!")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("NOME_NON_VALIDO"));
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "x".repeat(41))).andExpect(status().isBadRequest());
        invia(post("/api/admin/categorie"), admin, Map.of("nome", "   ")).andExpect(status().isBadRequest());
        // Appare tra quelle scelte da tutti
        assertThat(mvc.perform(get("/api/categorie")).andReturn().getResponse().getContentAsString()).contains("cibo-vino-e-bello");
    }

    @Test
    void unaCategoriaDisattivataNonSiPuPiuScegliere() throws Exception {
        JsonNode tutte = json.readTree(mvc.perform(get("/api/admin/categorie").with(come(admin))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        long id = tutte.get(0).get("id").asLong();
        String slug = tutte.get(0).get("slug").asText();

        invia(patch("/api/admin/categorie/" + id), admin, Map.of("attiva", false)).andExpect(jsonPath("$.attiva").value(false));
        assertThat(mvc.perform(get("/api/categorie")).andReturn().getResponse().getContentAsString()).doesNotContain("\"" + slug + "\"");
        // Nell'elenco dell'admin c'è ancora
        assertThat(mvc.perform(get("/api/admin/categorie").with(come(admin))).andReturn().getResponse().getContentAsString()).contains(slug);

        invia(patch("/api/admin/categorie/" + id), admin, Map.of("attiva", true)).andExpect(jsonPath("$.attiva").value(true));
        invia(patch("/api/admin/categorie/999999999"), admin, Map.of("attiva", true)).andExpect(status().isNotFound());
    }
}
