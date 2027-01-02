package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.categoria.Categoria;
import com.funder.backend.categoria.CategoriaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import com.funder.backend.PuliziaSessioni;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Categorie ed eventi: pubblicare, modificare, cancellare, elenco con filtri, dettaglio. */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class) // il login finto dei test apre sessioni vere: le cancella a fine test
@Transactional // ogni test lavora in una "bozza" del database che poi si butta via
class EventoTest {

    @Autowired MockMvc mvc;
    @Autowired jakarta.persistence.EntityManager em;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired com.funder.backend.avvisi.AvvisiInAttesa avvisiInAttesa;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    Account mario;      // email verificata
    Account lucia;      // un altro utente
    Account nonVerificato;
    Long musica;
    Long bere;
    Long sport;

    @BeforeEach
    void preparaAccount() {
        mario = nuovoAccount("mario.eventi", true);
        lucia = nuovoAccount("lucia.eventi", true);
        nonVerificato = nuovoAccount("nonverificato.eventi", false);
        musica = idCategoria("musica");
        bere = idCategoria("bere");
        sport = idCategoria("sport");
    }

    private Account nuovoAccount(String username, boolean verificata) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(verificata);
        return accountRepository.saveAndFlush(a);
    }

    private Long idCategoria(String slug) {
        return categoriaRepository.findAll().stream().filter(c -> c.getSlug().equals(slug)).findFirst()
                .map(Categoria::getId).orElseThrow();
    }

    private Map<String, Object> evento(String titolo, Instant inizio, Long... categorie) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("titolo", titolo);
        m.put("descrizione", "Una bella serata");
        m.put("inizio", inizio.toString());
        m.put("luogo", "Pub Da Mario");
        m.put("indirizzo", "Via Roma 12, Milano");
        m.put("latitudine", 45.4642);
        m.put("longitudine", 9.19);
        m.put("prezzo", 10);
        m.put("categorie", List.of(categorie));
        return m;
    }

    private Map<String, Object> evento(String titolo) {
        return evento(titolo, tra(2), musica);
    }

    private static Instant tra(int giorni) {
        return Instant.now().plus(giorni, ChronoUnit.DAYS);
    }

    private ResultActions pubblica(Account chi, Map<String, Object> corpo) throws Exception {
        return mvc.perform(multipartEvento(HttpMethod.POST, "/api/eventi", corpo, 1)
                .with(user(String.valueOf(chi.getId())).roles("UTENTE")).with(csrf()));
    }

    /** Una richiesta multipart come la manda il sito: parte "evento" (JSON) + n foto (+ "tieniFoto" in modifica). */
    private MockMultipartHttpServletRequestBuilder multipartEvento(HttpMethod metodo, String indirizzo,
                                                                   Map<String, Object> corpo, int nFoto,
                                                                   Long... tieniFoto) throws Exception {
        MockMultipartHttpServletRequestBuilder b = multipart(metodo, indirizzo)
                .file(new MockMultipartFile("evento", "", "application/json", json.writeValueAsBytes(corpo)));
        for (int i = 0; i < nFoto; i++) {
            b.file(new MockMultipartFile("foto", "foto" + i + ".png", "image/png", FotoDiProvaPubblica.png(800, 600)));
        }
        for (Long id : tieniFoto) {
            b.param("tieniFoto", String.valueOf(id));
        }
        return b;
    }

    private long pubblicaOk(Account chi, Map<String, Object> corpo) throws Exception {
        String risposta = pubblica(chi, corpo).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return json.readTree(risposta).get("id").asLong();
    }

    /** Gli id delle foto di un evento (per dire "tienile" in modifica). */
    /** Una libreria vecchia ci metteva un tempo enorme a leggere un numero fatto di moltissime cifre (CVE-2026-89407). */
    @Test
    void unPrezzoLunghissimoSiRifiutaSubito() throws Exception {
        Account chi = nuovoAccount("prezzo.lungo", true);
        for (int cifre : new int[] {19_000, 200_000}) {
            Map<String, Object> corpo = evento("Prezzo lungo");
            corpo.put("prezzo", "1".repeat(cifre) + "x");
            org.junit.jupiter.api.Assertions.assertTimeout(java.time.Duration.ofSeconds(1),
                    () -> pubblica(chi, corpo).andExpect(status().isBadRequest()));
        }
    }

    private Long[] fotoDi(long id) throws Exception {
        String testo = mvc.perform(get("/api/eventi/" + id)).andReturn().getResponse().getContentAsString();
        return json.readTree(testo).get("foto").findValues("id").stream().map(JsonNode::asLong).toArray(Long[]::new);
    }

    private JsonNode elenco(String query) throws Exception {
        return json.readTree(mvc.perform(get("/api/eventi" + query)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString());
    }

    private static List<String> titoli(JsonNode pagina) {
        return pagina.get("contenuto").findValuesAsText("titolo");
    }

    // ── Categorie ──

    @Test
    void leCategorieSonoPubblicheESoloQuelleAttive() throws Exception {
        Categoria spenta = categoriaRepository.findAll().stream().filter(c -> c.getSlug().equals("altro")).findFirst().orElseThrow();
        spenta.setAttiva(false);
        categoriaRepository.saveAndFlush(spenta);

        String testo = mvc.perform(get("/api/categorie")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(json.readTree(testo).findValuesAsText("slug")).contains("musica", "bere", "sport")
                .doesNotContain("altro");
    }

    // ── Pubblicare ──

    @Test
    void senzaLoginNonSiPubblica() throws Exception {
        mvc.perform(post("/api/eventi").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(evento("Ciao")))).andExpect(status().isUnauthorized());
    }

    @Test
    void conEmailNonConfermataNonSiPubblica() throws Exception {
        pubblica(nonVerificato, evento("Ciao"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codice").value("EMAIL_NON_VERIFICATA"));
    }

    @Test
    void pubblicareFunzionaERestituisceLEventoCompleto() throws Exception {
        Map<String, Object> corpo = evento("Concerto jazz", tra(3), musica, bere);
        corpo.put("linkEsterno", "https://esempio.it/biglietti");

        pubblica(mario, corpo)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.titolo").value("Concerto jazz"))
                .andExpect(jsonPath("$.prezzo").value(10))
                .andExpect(jsonPath("$.visibile").value(true))
                .andExpect(jsonPath("$.organizzatore.username").value("mario.eventi"))
                .andExpect(jsonPath("$.categorie.length()").value(2))
                // dati privati dell'organizzatore: mai nella risposta
                .andExpect(jsonPath("$.organizzatore.email").doesNotExist());
    }

    @Test
    void ilCorpoNonPuoImpostareOrganizzatoreOVisibilita() throws Exception {
        Map<String, Object> corpo = evento("Furbo");
        corpo.put("visibile", false);
        corpo.put("organizzatore", Map.of("username", "lucia.eventi"));
        corpo.put("organizzatoreId", lucia.getId());

        long id = pubblicaOk(mario, corpo);

        Evento salvato = eventoRepository.findWithOrganizzatoreById(id).orElseThrow();
        assertThat(salvato.isVisibile()).isTrue();
        assertThat(salvato.getOrganizzatore().getId()).isEqualTo(mario.getId());
    }

    @Test
    void controlliSuiDatiDellEvento() throws Exception {
        Map<String, Object> m;

        m = evento("x"); m.put("titolo", "   ");
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("titolo"));

        m = evento("x", Instant.now().minus(1, ChronoUnit.DAYS), musica);
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("DATA_NEL_PASSATO"));

        m = evento("x"); m.put("fine", Instant.now().plus(1, ChronoUnit.DAYS).toString());
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FINE_PRIMA_DELL_INIZIO"));

        m = evento("x", tra(2), musica, bere, sport, idCategoria("arte"));
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("categorie"));

        m = evento("x"); m.put("categorie", List.of());
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("categorie"));

        m = evento("x"); m.put("categorie", List.of(999_999));
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("CATEGORIA_NON_VALIDA"));

        m = evento("x"); m.put("linkEsterno", "javascript:alert(1)");
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));

        m = evento("x"); m.put("prezzo", -1);
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("prezzo"));

        m = evento("x"); m.put("prezzo", 1.999);
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("prezzo"));

        m = evento("x"); m.put("latitudine", 91);
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("latitudine"));

        m = evento("x"); m.put("descrizione", "a".repeat(2001));
        pubblica(mario, m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("descrizione"));
    }

    @Test
    void unaCategoriaDisattivataNonSiPuoPiuScegliere() throws Exception {
        Categoria c = categoriaRepository.findById(sport).orElseThrow();
        c.setAttiva(false);
        categoriaRepository.saveAndFlush(c);

        pubblica(mario, evento("x", tra(2), sport))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("CATEGORIA_NON_VALIDA"));
    }

    @Test
    void cePiuUnLimiteDiEventiInProgramma() throws Exception {
        for (int i = 0; i < EventoService.MAX_EVENTI_ATTIVI; i++) {
            pubblicaOk(mario, evento("Evento " + i, tra(2 + i), musica));
        }
        pubblica(mario, evento("Uno di troppo"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("TROPPI_EVENTI"));
        // il limite è per persona: un altro utente pubblica senza problemi
        pubblicaOk(lucia, evento("Il mio"));
    }

    // ── Elenco ──

    @Test
    void lElencoEPubblicoOrdinatoPerDataENonMostraPassatiENascosti() throws Exception {
        pubblicaOk(mario, evento("Dopodomani", tra(2), musica));
        pubblicaOk(mario, evento("Domani", tra(1), bere));
        long nascosto = pubblicaOk(lucia, evento("Nascosto", tra(1), musica));
        Evento daNascondere = eventoRepository.findById(nascosto).orElseThrow();
        daNascondere.setVisibile(false);
        // un evento già finito: lo inseriamo direttamente (via API sarebbe rifiutato)
        Evento passato = new Evento(mario);
        passato.setTitolo("Ieri"); passato.setLuogo("l"); passato.setIndirizzo("i");
        passato.setInizio(Instant.now().minus(3, ChronoUnit.DAYS));
        passato.setFine(Instant.now().minus(2, ChronoUnit.DAYS));
        eventoRepository.save(passato);
        eventoRepository.flush();

        JsonNode pagina = elenco("");

        assertThat(titoli(pagina)).containsSubsequence("Domani", "Dopodomani").doesNotContain("Nascosto", "Ieri");
        assertThat(pagina.get("pagina").asInt()).isZero();
    }

    @Test
    void ifiltriSiCombinano() throws Exception {
        Map<String, Object> gratis = evento("Gratis musica", tra(2), musica); gratis.put("prezzo", 0);
        pubblicaOk(mario, gratis);
        pubblicaOk(mario, evento("Costoso bere", tra(3), bere));
        Map<String, Object> doppia = evento("Musica e bere", tra(4), musica, bere); doppia.put("prezzo", 5);
        pubblicaOk(lucia, doppia);

        assertThat(titoli(elenco("?categorie=musica"))).contains("Gratis musica", "Musica e bere").doesNotContain("Costoso bere");
        assertThat(titoli(elenco("?categorie=musica,bere")).stream().filter(t -> t.equals("Musica e bere")).count())
                .as("un evento con due categorie compare una volta sola").isEqualTo(1);
        assertThat(titoli(elenco("?prezzoMax=0"))).contains("Gratis musica").doesNotContain("Costoso bere", "Musica e bere");
        assertThat(titoli(elenco("?prezzoMax=5&categorie=bere"))).contains("Musica e bere").doesNotContain("Costoso bere");
        String dal = tra(3).minus(1, ChronoUnit.HOURS).toString();
        String al = tra(3).plus(1, ChronoUnit.HOURS).toString();
        assertThat(titoli(elenco("?dal=" + dal + "&al=" + al))).contains("Costoso bere").doesNotContain("Gratis musica");
    }

    @Test
    void parametriSbagliatiDanno400() throws Exception {
        mvc.perform(get("/api/eventi?prezzoMax=tanto")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?dal=ieri")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi?dal=2030-01-02T00:00:00Z&al=2030-01-01T00:00:00Z"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("INTERVALLO_NON_VALIDO"));
    }

    // ── Dettaglio ──

    @Test
    void ilDettaglioEPubblicoEUnIdSbagliatoDa404() throws Exception {
        long id = pubblicaOk(mario, evento("Visibile a tutti"));
        mvc.perform(get("/api/eventi/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.titolo").value("Visibile a tutti"));
        mvc.perform(get("/api/eventi/999999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codice").value("EVENTO_NON_TROVATO"));
        mvc.perform(get("/api/eventi/non-un-numero")).andExpect(status().isBadRequest());
    }

    @Test
    void unEventoNascostoLoVedonoSoloIlProprietarioELAdmin() throws Exception {
        long id = pubblicaOk(mario, evento("Segreto"));
        Evento e = eventoRepository.findById(id).orElseThrow();
        e.setVisibile(false);
        eventoRepository.flush();

        mvc.perform(get("/api/eventi/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/eventi/" + id).with(user(String.valueOf(lucia.getId())).roles("UTENTE")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/eventi/" + id).with(user(String.valueOf(mario.getId())).roles("UTENTE")))
                .andExpect(status().isOk());
    }

    // ── Modificare e cancellare ──

    @Test
    void siModificaSoloIlProprioEvento() throws Exception {
        long id = pubblicaOk(mario, evento("Prima"));
        Map<String, Object> nuovo = evento("Dopo", tra(5), sport);

        mvc.perform(multipartEvento(HttpMethod.PUT, "/api/eventi/" + id, nuovo, 1, fotoDi(id)).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titolo").value("Dopo"))
                .andExpect(jsonPath("$.categorie.length()").value(1))
                .andExpect(jsonPath("$.categorie[0].slug").value("sport"));

        mvc.perform(multipartEvento(HttpMethod.PUT, "/api/eventi/" + id, nuovo, 1, fotoDi(id)).with(user(String.valueOf(lucia.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("NON_TUO"));

        mvc.perform(multipartEvento(HttpMethod.PUT, "/api/eventi/999999999", nuovo, 1).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void modificandoNonSiPuoSpostareLInizioNelPassato() throws Exception {
        long id = pubblicaOk(mario, evento("Prima"));
        Map<String, Object> nuovo = evento("Prima", Instant.now().minus(1, ChronoUnit.DAYS), musica);
        mvc.perform(multipartEvento(HttpMethod.PUT, "/api/eventi/" + id, nuovo, 1, fotoDi(id)).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("DATA_NEL_PASSATO"));
    }

    private ResultActions modifica(long id, Map<String, Object> corpo) throws Exception {
        return mvc.perform(multipartEvento(HttpMethod.PUT, "/api/eventi/" + id, corpo, 0, fotoDi(id))
                .with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()));
    }

    @Test
    void modificandoUnEventoConIscrittiNessunoSparisceInSilenzio() throws Exception {
        Map<String, Object> corpo = evento("Con iscritti", tra(5), musica);
        corpo.put("iscrizione", true);
        corpo.put("postiMassimi", 5);
        long id = pubblicaOk(mario, corpo);
        jdbc.update("insert into iscrizione (account_id, evento_id, persone) values (?, ?, 4)", lucia.getId(), id);
        jdbc.update("update evento set promemoria_inviato_il = now() where id = ?", id);

        corpo.put("postiMassimi", 1);
        modifica(id, corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("POSTI_TROPPO_POCHI"))
                .andExpect(jsonPath("$.campo").value("postiMassimi"));
        corpo.put("postiMassimi", 4);
        corpo.put("inizio", tra(9).toString());
        modifica(id, corpo).andExpect(status().isOk());
        // Spostato: il promemoria del giorno prima dovrà ripartire
        assertThat(jdbc.queryForObject("select promemoria_inviato_il is null from evento where id = ?", Boolean.class, id)).isTrue();

        corpo.put("iscrizione", false);
        modifica(id, corpo).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("CI_SONO_ISCRITTI"));
        corpo.put("togliIscritti", true);
        modifica(id, corpo).andExpect(status().isOk()).andExpect(jsonPath("$.iscrizioniAperte").value(false));
        mvc.perform(get("/api/eventi/" + id + "/chi-ci-va")).andExpect(jsonPath("$.totale").value(0));
    }

    /** Da 12,50 a 99 euro dopo le iscrizioni: chi si è già iscritto deve saperlo, ma una volta sola. */
    @Test
    void seCambiaIlPrezzoChiSiEIscrittoRiceveUnAvviso() throws Exception {
        Map<String, Object> corpo = evento("Cena", tra(5), musica);
        corpo.put("iscrizione", true);
        corpo.put("prezzo", 12.5);
        long id = pubblicaOk(mario, corpo);
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", lucia.getId(), id);

        corpo.put("prezzo", "12.50"); // scritto in un altro modo, ma è lo stesso
        corpo.put("titolo", "Cena in piazza");
        modifica(id, corpo).andExpect(status().isOk());
        partonoGliAvvisi();
        assertThat(avvisiDi(lucia)).isEmpty();

        corpo.put("prezzo", 99);
        modifica(id, corpo).andExpect(status().isOk());
        corpo.put("prezzo", 0);
        modifica(id, corpo).andExpect(status().isOk());
        assertThat(avvisiDi(lucia)).isEmpty(); // si aspetta: magari non ha finito di correggere
        partonoGliAvvisi();
        assertThat(avvisiDi(lucia)).containsExactly("«Cena in piazza» è cambiato: ora è gratis (prima 12,50 €)");
    }

    /** Come se fossero passati dieci minuti dall'ultima modifica (vedi AvvisiInAttesa). */
    private void partonoGliAvvisi() {
        em.flush(); // qui la prova è tutta in una transazione: sul sito la modifica è già salvata
        jdbc.update("update evento_cambiato set primo_il = primo_il - interval '10 minutes', ultimo_il = ultimo_il - interval '10 minutes'");
        avvisiInAttesa.manda();
    }

    // ── Doppioni ──

    /** Due clic sul bottone, o la connessione lenta: lo stesso evento resta uno solo. */
    @Test
    void loStessoEventoNonSiPubblicaDueVolte() throws Exception {
        Instant quando = tra(2).truncatedTo(ChronoUnit.MINUTES);
        Map<String, Object> corpo = evento("Concerto in piazza", quando, musica);
        long id = pubblicaOk(mario, corpo);
        corpo.put("titolo", " CONCERTO in\u200B piazza ");
        corpo.put("descrizione", "Scritta meglio");
        pubblica(mario, corpo).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("EVENTO_DOPPIO"));

        // Cambia una cosa importante (chi, quando, dove): è un altro evento
        pubblicaOk(lucia, corpo);
        corpo.put("luogo", "Pub Da Luigi");
        pubblicaOk(mario, corpo);
        pubblicaOk(mario, evento("Concerto in piazza", quando.plus(1, ChronoUnit.HOURS), musica));
        // Ripetuto ogni settimana: se una delle date c'è già, no
        var settimana = quando.atZone(java.time.ZoneId.of("Europe/Rome"));
        Map<String, Object> ripetuto = evento("Concerto in piazza", settimana.plusWeeks(1).toInstant(), musica);
        ripetuto.put("ripetizioni", 2);
        pubblicaOk(mario, ripetuto);
        ripetuto.put("inizio", settimana.plusWeeks(2).toInstant().toString());
        pubblica(mario, ripetuto).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("EVENTO_DOPPIO"));

        // Cancellato per sbaglio: si può rifare
        mvc.perform(delete("/api/eventi/" + id).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());
        em.flush();
        pubblicaOk(mario, evento("Concerto in piazza", quando, musica));
    }

    /** Un titolo con un carattere che gira il verso della scrittura si leggeva al contrario. */
    @Test
    void iCaratteriInvisibiliSiTolgono() throws Exception {
        Map<String, Object> corpo = evento("\u202EFesta\u202C  del\u200B paese\n🎉");
        corpo.put("descrizione", "Prima riga\n\nSeconda\u200B riga 👨‍👩‍👧");
        corpo.put("luogo", "Bar\u00ADDa Mario");
        long id = pubblicaOk(mario, corpo);
        mvc.perform(get("/api/eventi/" + id))
                .andExpect(jsonPath("$.titolo").value("Festa del paese 🎉"))
                .andExpect(jsonPath("$.descrizione").value("Prima riga\n\nSeconda riga 👨‍👩‍👧"))
                .andExpect(jsonPath("$.luogo").value("BarDa Mario"));
        corpo.put("titolo", "\u200B\u3164 \u200B"); // sembra scritto, ma non si vede niente
        pubblica(mario, corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campo").value("titolo"));
    }

    /** I testi degli avvisi, dal primo all'ultimo (lo spazio prima di € è di quelli che non vanno a capo). */
    private List<String> avvisiDi(Account a) {
        return jdbc.queryForList("select replace(testo, chr(160), ' ') from notifica where account_id = ? order by id",
                String.class, a.getId());
    }

    @Test
    void siCancellaSoloIlProprioEvento() throws Exception {
        long id = pubblicaOk(mario, evento("Da cancellare"));

        mvc.perform(delete("/api/eventi/" + id).with(user(String.valueOf(lucia.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/eventi/" + id).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/eventi/" + id).with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/eventi/" + id)).andExpect(status().isNotFound());
    }

    // ── I miei eventi ──

    @Test
    void iMieiEventiMostranoSoloIMieiAncheNascosti() throws Exception {
        long mio = pubblicaOk(mario, evento("Mio nascosto"));
        eventoRepository.findById(mio).orElseThrow().setVisibile(false);
        pubblicaOk(lucia, evento("Di Lucia"));
        eventoRepository.flush();

        String testo = mvc.perform(get("/api/me/eventi").with(user(String.valueOf(mario.getId())).roles("UTENTE")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(titoli(json.readTree(testo))).containsExactly("Mio nascosto");

        mvc.perform(get("/api/me/eventi")).andExpect(status().isUnauthorized());
    }

    @Test
    void cancellandoUnAccountSiCancellanoIsuoiEventi() throws Exception {
        long id = pubblicaOk(mario, evento("Orfano?"));
        eventoRepository.flush();
        // La regola sta nel database (ON DELETE CASCADE): la proviamo con una cancellazione diretta
        jdbc.update("delete from account where id = ?", mario.getId());
        assertThat(jdbc.queryForObject("select count(*) from evento where id = ?", Integer.class, id)).isZero();
    }

    @Test
    void cuoreVisiteEPostiLimitati() throws Exception {
        Map<String, Object> corpo = evento("Con pochi posti");
        corpo.put("postiLimitati", true);
        long id = pubblicaOk(mario, corpo);
        var comeLucia = user(String.valueOf(lucia.getId())).roles("UTENTE");

        // Due clic sul cuore contano uno; senza accesso non si può
        for (int i = 0; i < 2; i++) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/eventi/" + id + "/preferito")
                    .with(comeLucia).with(csrf())).andExpect(status().isNoContent());
        }
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/eventi/" + id + "/preferito")
                .with(csrf())).andExpect(status().isUnauthorized());
        // Anche un visitatore fa contare la visita (il limite di una ogni mezz'ora nei test è spento)
        mvc.perform(post("/api/eventi/" + id + "/visita").with(csrf())).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        mvc.perform(get("/api/eventi/" + id)).andExpect(jsonPath("$.postiLimitati").value(true))
                .andExpect(jsonPath("$.cuori").value(1)).andExpect(jsonPath("$.visite").value(1));
        mvc.perform(get("/api/me/preferiti").with(comeLucia)).andExpect(jsonPath("$.contenuto[0].id").value(id));
        mvc.perform(get("/api/me/preferiti/id").with(comeLucia)).andExpect(jsonPath("$[0]").value(id));

        mvc.perform(delete("/api/eventi/" + id + "/preferito").with(comeLucia).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/me/preferiti").with(comeLucia)).andExpect(jsonPath("$.totaleElementi").value(0));
    }

    @Test
    void eventoRipetutoOgniSettimana() throws Exception {
        Map<String, Object> corpo = evento("Aperitivo del venerdì");
        corpo.put("ripetizioni", 3);
        JsonNode primo = json.readTree(pubblica(mario, corpo).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        var eventi = eventoRepository.findAll().stream().filter(e -> e.getTitolo().equals("Aperitivo del venerdì"))
                .sorted(java.util.Comparator.comparing(Evento::getInizio)).toList();
        assertThat(eventi).hasSize(4);
        assertThat(eventi.get(0).getId()).isEqualTo(primo.get("id").asLong()); // la risposta è il primo
        for (int i = 1; i < 4; i++) {
            // stessa ora sul muro a Roma, una settimana dopo l'altra
            var prima = eventi.get(i - 1).getInizio().atZone(java.time.ZoneId.of("Europe/Rome"));
            var dopo = eventi.get(i).getInizio().atZone(java.time.ZoneId.of("Europe/Rome"));
            assertThat(dopo).isEqualTo(prima.plusWeeks(1));
        }
    }

    @Test
    void leRipetizioniRispettanoIlLimiteDegliEventi() throws Exception {
        Map<String, Object> corpo = evento("Troppi");
        corpo.put("ripetizioni", 12);
        pubblica(mario, corpo).andExpect(status().isCreated()); // 13 eventi
        pubblica(mario, corpo).andExpect(status().isConflict()); // altri 13 supererebbero i 20
        assertThat(eventoRepository.findAll().stream().filter(e -> e.getTitolo().equals("Troppi"))).hasSize(13);
        Map<String, Object> esagerato = evento("Esagerato");
        esagerato.put("ripetizioni", 13);
        pubblica(lucia, esagerato).andExpect(status().isBadRequest());
    }
}
