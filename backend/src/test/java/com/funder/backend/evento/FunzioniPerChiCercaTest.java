package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Ricerca per parola, mappa, eventi simili e link da condividere. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class FunzioniPerChiCercaTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;

    long jazz;
    long rock;
    long mercatino;

    private long evento(long organizzatore, String titolo, String descrizione, String luogo, double lat, double lng,
                        String giorni, String categoria) {
        long id = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, descrizione, inizio, luogo, indirizzo, latitudine, longitudine)
                values (?, ?, ?, now() + interval '%s days', ?, 'Via Roma 1', ?, ?) returning id""".formatted(giorni),
                Long.class, organizzatore, titolo, descrizione, luogo, lat, lng);
        jdbc.update("insert into evento_categoria (evento_id, categoria_id) select ?, id from categoria where slug = ?", id, categoria);
        return id;
    }

    @BeforeEach
    void prepara() {
        Account a = accountRepository.saveAndFlush(Account.nuovo("cerca@funder.test", "hash", "cerca.test", LocalDate.of(1990, 1, 1)));
        jazz = evento(a.getId(), "Serata jazz", "Trio dal vivo", "Blue Note", 45.4642, 9.19, "2", "musica");
        rock = evento(a.getId(), "Notte rock", "100% energia", "Cantina Nera", 45.47, 9.2, "3", "musica");
        mercatino = evento(a.getId(), "Mercatino di Natale", null, "Piazza Duomo", 45.1, 7.6, "4", "mercatini");
    }

    /** I parametri a coppie (nome, valore): così MockMvc li codifica una volta sola. */
    private List<String> titoli(String... coppie) throws Exception {
        var richiesta = get("/api/eventi");
        for (int i = 0; i < coppie.length; i += 2) {
            richiesta.param(coppie[i], coppie[i + 1]);
        }
        JsonNode risposta = json.readTree(mvc.perform(richiesta).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        List<String> titoli = new ArrayList<>();
        risposta.get("contenuto").forEach(e -> titoli.add(e.get("titolo").asText()));
        return titoli;
    }

    @Test
    void ricercaPerParola() throws Exception {
        assertThat(titoli("q", "JAZZ")).containsExactly("Serata jazz"); // titolo, senza badare alle maiuscole
        assertThat(titoli("q", "cantina")).containsExactly("Notte rock"); // luogo
        assertThat(titoli("q", "dal vivo")).containsExactly("Serata jazz"); // descrizione
        assertThat(titoli("q", "%")).containsExactly("Notte rock"); // il % si cerca come simbolo, non come "tutto"
        assertThat(titoli("q", "_")).isEmpty();
        assertThat(titoli("q", "  ")).hasSize(3); // solo spazi = nessun filtro
        assertThat(titoli("q", "rock", "categorie", "mercatini")).isEmpty(); // insieme agli altri filtri
        // Insieme alla ricerca per distanza
        assertThat(titoli("q", "rock", "lat", "45.46", "lng", "9.19", "raggioKm", "10")).containsExactly("Notte rock");
        assertThat(titoli("q", "mercatino", "lat", "45.46", "lng", "9.19", "raggioKm", "10")).isEmpty();
    }

    @Test
    void mappaConGliStessiFiltri() throws Exception {
        mvc.perform(get("/api/eventi/mappa")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].latitudine").isNumber());
        mvc.perform(get("/api/eventi/mappa").param("q", "jazz")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titolo").value("Serata jazz"));
        mvc.perform(get("/api/eventi/mappa?lat=45.46&lng=9.19&raggioKm=10")).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void eventiSimili() throws Exception {
        mvc.perform(get("/api/eventi/" + jazz + "/simili")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].titolo").value("Notte rock"));
        mvc.perform(get("/api/eventi/" + mercatino + "/simili")).andExpect(jsonPath("$.length()").value(0));
        jdbc.update("update evento set visibile = false where id = ?", rock);
        entityManager.clear();
        mvc.perform(get("/api/eventi/" + jazz + "/simili")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/eventi/" + rock + "/simili")).andExpect(status().isNotFound());
    }

    @Test
    void linkDaCondividere() throws Exception {
        jdbc.update("update evento set titolo = 'Jazz <b>& \"rock\"' where id = ?", jazz);
        entityManager.clear();
        String html = mvc.perform(get("/condividi/" + jazz)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("og:title").contains("Jazz &lt;b&gt;&amp; &quot;rock&quot;").contains("og:description")
                .contains("/eventi/" + jazz).doesNotContain("<b>&");
        jdbc.update("update evento set visibile = false where id = ?", jazz);
        entityManager.clear();
        mvc.perform(get("/condividi/" + jazz)).andExpect(status().isNotFound());
        mvc.perform(get("/condividi/999999")).andExpect(status().isNotFound());
    }
}
