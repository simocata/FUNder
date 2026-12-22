package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.CategoriaRepository;
import com.funder.backend.geocodifica.Geocoder;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Ricerca per distanza (PostGIS) e geocodifica (con Nominatim finto: i test non usano internet). */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@Transactional
class RicercaVicinaTest {

    // Milano centro, Monza (~15 km da Milano), Roma (~480 km)
    static final double[] MILANO = {45.4642, 9.1900};
    static final double[] MONZA = {45.5845, 9.2744};
    static final double[] ROMA = {41.9028, 12.4964};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired EventoRepository eventoRepository;

    @MockitoBean Geocoder geocoder;
    @MockitoBean com.funder.backend.geocodifica.Suggeritore suggeritore;

    @Test
    void dallaPosizioneAllaCitta() throws Exception {
        when(geocoder.citta(45.46, 9.19)).thenReturn(Optional.of("Milano"));
        mvc.perform(get("/api/geocodifica/citta?lat=45.46&lng=9.19")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.nome").value("Milano"));
        mvc.perform(get("/api/geocodifica/citta?lat=120&lng=9.19")).andExpect(status().isBadRequest());
    }

    @Test
    void iSuggerimentiSonoPerTuttiAncheSenzaLogin() throws Exception {
        // Servono al campo «Dove» della home, che usa anche chi non è registrato
        when(suggeritore.suggerisci("Duomo")).thenReturn(java.util.List.of(
                new com.funder.backend.geocodifica.Suggeritore.Suggerimento("Duomo di Milano", "Piazza del Duomo, Milano", 45.4641, 9.1919)));
        mvc.perform(get("/api/geocodifica/suggerimenti?q=Duomo")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].nome").value("Duomo di Milano"));
    }

    Account organizzatore;
    Categoria musica;
    Categoria sport;

    @BeforeEach
    void prepara() {
        Account a = Account.nuovo("vicina@funder.test", "hash", "vicina.test", LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        organizzatore = accountRepository.saveAndFlush(a);
        musica = categoriaRepository.findAll().stream().filter(c -> c.getSlug().equals("musica")).findFirst().orElseThrow();
        sport = categoriaRepository.findAll().stream().filter(c -> c.getSlug().equals("sport")).findFirst().orElseThrow();
    }

    private Evento evento(String titolo, double[] posizione, int giorni, double prezzo, Categoria categoria) {
        Evento e = new Evento(organizzatore);
        e.setTitolo(titolo);
        e.setLuogo("Luogo");
        e.setIndirizzo("Indirizzo");
        e.setLatitudine(posizione[0]);
        e.setLongitudine(posizione[1]);
        e.setInizio(Instant.now().plus(giorni, ChronoUnit.DAYS));
        e.setPrezzo(BigDecimal.valueOf(prezzo));
        e.getCategorie().add(categoria);
        return eventoRepository.saveAndFlush(e);
    }

    private JsonNode cerca(String query) throws Exception {
        return json.readTree(mvc.perform(get("/api/eventi?" + query)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString());
    }

    private static List<String> titoli(JsonNode pagina) {
        return pagina.get("contenuto").findValuesAsText("titolo");
    }

    @Test
    void ivicinaniVengonoPrimaConLaDistanza() throws Exception {
        evento("Roma", ROMA, 1, 0, musica);
        evento("Monza", MONZA, 1, 0, musica);
        evento("Milano", MILANO, 5, 0, musica); // più lontano nel tempo, ma più vicino a chi cerca

        JsonNode risposta = cerca("lat=45.4642&lng=9.19&raggioKm=200");
        assertThat(titoli(risposta)).containsExactly("Milano", "Monza"); // Roma è a 480 km: fuori
        JsonNode primo = risposta.get("contenuto").get(0);
        JsonNode secondo = risposta.get("contenuto").get(1);
        assertThat(primo.get("distanzaKm").asDouble()).isLessThan(0.2);
        assertThat(secondo.get("distanzaKm").asDouble()).isBetween(13.0, 17.0);
        assertThat(risposta.get("totaleElementi").asInt()).isEqualTo(2);
    }

    @Test
    void ilRaggioLimitaEIlPredefinitoE25Km() throws Exception {
        evento("Roma", ROMA, 1, 0, musica);
        evento("Monza", MONZA, 1, 0, musica);
        evento("Milano", MILANO, 1, 0, musica);

        assertThat(titoli(cerca("lat=45.4642&lng=9.19&raggioKm=5"))).containsExactly("Milano");
        assertThat(titoli(cerca("lat=45.4642&lng=9.19"))).containsExactlyInAnyOrder("Milano", "Monza");
    }

    @Test
    void senzaPosizioneNonCeDistanza() throws Exception {
        evento("Milano", MILANO, 1, 0, musica);
        JsonNode risposta = cerca("");
        assertThat(risposta.get("contenuto").get(0).get("distanzaKm").isNull()).isTrue();
    }

    @Test
    void ilRaggioSiCombinaConGliAltriFiltri() throws Exception {
        evento("Concerto gratis", MILANO, 1, 0, musica);
        evento("Concerto caro", MILANO, 2, 30, musica);
        evento("Partita", MILANO, 3, 0, sport);
        Evento nascosto = evento("Nascosto", MILANO, 1, 0, musica);
        nascosto.setVisibile(false);
        // un evento già finito
        Evento passato = evento("Passato", MILANO, -3, 0, musica);
        passato.setFine(Instant.now().minus(2, ChronoUnit.DAYS));
        eventoRepository.flush();

        String vicino = "lat=45.4642&lng=9.19&raggioKm=10";
        assertThat(titoli(cerca(vicino))).containsExactlyInAnyOrder("Concerto gratis", "Concerto caro", "Partita");
        assertThat(titoli(cerca(vicino + "&categorie=musica"))).containsExactlyInAnyOrder("Concerto gratis", "Concerto caro");
        assertThat(titoli(cerca(vicino + "&categorie=musica&prezzoMax=0"))).containsExactly("Concerto gratis");
        assertThat(titoli(cerca(vicino + "&categorie=sport,musica&prezzoMax=0"))).containsExactlyInAnyOrder("Concerto gratis", "Partita");
        String dal = Instant.now().plus(2, ChronoUnit.DAYS).minus(1, ChronoUnit.HOURS).toString();
        String al = Instant.now().plus(2, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS).toString();
        assertThat(titoli(cerca(vicino + "&dal=" + dal + "&al=" + al))).containsExactly("Concerto caro");
    }

    @Test
    void posizioneERaggioSbagliatiDanno400() throws Exception {
        mvc.perform(get("/api/eventi?lat=45")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("POSIZIONE_NON_VALIDA"));
        mvc.perform(get("/api/eventi?lng=9")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?lat=91&lng=9")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("POSIZIONE_NON_VALIDA"));
        mvc.perform(get("/api/eventi?lat=45&lng=181")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?lat=45&lng=9&raggioKm=0")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("RAGGIO_NON_VALIDO"));
        mvc.perform(get("/api/eventi?lat=45&lng=9&raggioKm=-5")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?lat=45&lng=9&raggioKm=500")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?lat=abc&lng=9")).andExpect(status().isBadRequest());
    }

    // ── Geocodifica ──

    @Test
    void laGeocodificaEPubblicaETrovaIluoghi() throws Exception {
        when(geocoder.cerca("Milano")).thenReturn(Optional.of(new Geocoder.Posizione(45.4642, 9.19, "Milano, Lombardia, Italia")));
        when(geocoder.cerca("Luogo che non esiste")).thenReturn(Optional.empty());

        mvc.perform(get("/api/geocodifica?q=Milano")).andExpect(status().isOk())
                .andExpect(jsonPath("$.latitudine").value(45.4642)).andExpect(jsonPath("$.longitudine").value(9.19))
                .andExpect(jsonPath("$.nome").value("Milano, Lombardia, Italia"));
        mvc.perform(get("/api/geocodifica?q=Luogo che non esiste")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codice").value("LUOGO_NON_TROVATO"));
        mvc.perform(get("/api/geocodifica?q=ab")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/geocodifica?q=" + "a".repeat(201))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/geocodifica")).andExpect(status().isBadRequest());
    }
}
