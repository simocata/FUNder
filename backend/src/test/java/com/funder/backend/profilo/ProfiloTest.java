package com.funder.backend.profilo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.evento.Evento;
import com.funder.backend.evento.EventoRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Profili pubblici, segui / non seguire, dai profili che segui, modifica del profilo, foto profilo. */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class ProfiloTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired JdbcTemplate jdbc;

    Account mario;
    Account lucia;
    Account anna;

    @BeforeEach
    void prepara() {
        mario = account("mario.profilo");
        lucia = account("lucia.profilo");
        anna = account("anna.profilo");
        mario.setNome("Mario Rossi");
        mario.setBio("Organizzo serate");
        accountRepository.saveAndFlush(mario);
    }

    private Account account(String username) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        return accountRepository.saveAndFlush(a);
    }

    private RequestPostProcessor come(Account a) {
        return user(String.valueOf(a.getId())).roles("UTENTE");
    }

    private Evento evento(Account chi, String titolo, int giorni, boolean visibile) {
        Evento e = new Evento(chi);
        e.setTitolo(titolo);
        e.setLuogo("l");
        e.setIndirizzo("i");
        e.setInizio(Instant.now().plus(giorni, ChronoUnit.DAYS));
        e.setVisibile(visibile);
        return eventoRepository.saveAndFlush(e);
    }

    private JsonNode leggi(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    // ── Profilo pubblico ──

    @Test
    void ilProfiloEPubblicoENonMostraDatiPrivati() throws Exception {
        mvc.perform(get("/api/profili/mario.profilo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("mario.profilo"))
                .andExpect(jsonPath("$.nome").value("Mario Rossi"))
                .andExpect(jsonPath("$.bio").value("Organizzo serate"))
                .andExpect(jsonPath("$.seguaci").value(0))
                .andExpect(jsonPath("$.loSeguo").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.dataNascita").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        // maiuscole nell'indirizzo: stesso profilo
        mvc.perform(get("/api/profili/MARIO.Profilo")).andExpect(status().isOk());
    }

    @Test
    void profiliInesistentiSospesiOIncompletiNonEsistono() throws Exception {
        mvc.perform(get("/api/profili/nessuno.qui")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codice").value("PROFILO_NON_TROVATO"));
        lucia.setSospeso(true);
        accountRepository.saveAndFlush(lucia);
        mvc.perform(get("/api/profili/lucia.profilo")).andExpect(status().isNotFound());
        anna.setRegistrazioneCompletata(false);
        anna.setTerminiAccettatiIl(null);
        anna.setDataNascita(null);
        anna.setUsername(null);
        accountRepository.saveAndFlush(anna);
    }

    @Test
    void ilProfiloMostraSoloGliEventiInProgrammaVisibili() throws Exception {
        evento(mario, "Domani", 1, true);
        evento(mario, "Tra due giorni", 2, true);
        evento(mario, "Nascosto", 1, false);
        evento(mario, "Vecchio", -5, true);
        evento(lucia, "Di Lucia", 1, true);

        JsonNode pagina = leggi(mvc.perform(get("/api/profili/mario.profilo/eventi")).andExpect(status().isOk()));
        assertThat(pagina.get("contenuto").findValuesAsText("titolo")).containsExactly("Domani", "Tra due giorni");
    }

    // ── Segui ──

    @Test
    void siSegueSiVedeIlConteggioESiSmetteDiSeguire() throws Exception {
        mvc.perform(post("/api/profili/mario.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/profili/mario.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent()); // di nuovo: nessun errore
        mvc.perform(post("/api/profili/mario.profilo/segui").with(come(anna)).with(csrf())).andExpect(status().isNoContent());

        mvc.perform(get("/api/profili/mario.profilo").with(come(lucia)))
                .andExpect(jsonPath("$.seguaci").value(2)).andExpect(jsonPath("$.loSeguo").value(true))
                .andExpect(jsonPath("$.sonoIo").value(false));
        mvc.perform(get("/api/profili/lucia.profilo").with(come(lucia)))
                .andExpect(jsonPath("$.seguiti").value(1)).andExpect(jsonPath("$.sonoIo").value(true));

        mvc.perform(delete("/api/profili/mario.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/profili/mario.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/profili/mario.profilo").with(come(lucia)))
                .andExpect(jsonPath("$.seguaci").value(1)).andExpect(jsonPath("$.loSeguo").value(false));
    }

    @Test
    void nonSiSegueSeStessiENonSiSegueSenzaLogin() throws Exception {
        mvc.perform(post("/api/profili/mario.profilo/segui").with(come(mario)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("SEGUI_TE_STESSO"));
        mvc.perform(post("/api/profili/mario.profilo/segui").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/profili/mario.profilo/segui").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/profili/nessuno.qui/segui").with(come(lucia)).with(csrf())).andExpect(status().isNotFound());
        // il database rifiuta comunque "seguire se stessi"
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("insert into segue (seguace_id, seguito_id) values (?, ?)", mario.getId(), mario.getId()));
    }

    @Test
    void daiProfiliCheSeguiMostraSoloGliEventiDiChiSeguo() throws Exception {
        evento(mario, "Di Mario", 2, true);
        evento(mario, "Di Mario nascosto", 1, false);
        evento(anna, "Di Anna", 1, true);
        evento(lucia, "Mia", 1, true);
        mvc.perform(post("/api/profili/mario.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/profili/anna.profilo/segui").with(come(lucia)).with(csrf())).andExpect(status().isNoContent());

        JsonNode pagina = leggi(mvc.perform(get("/api/eventi/seguiti").with(come(lucia))).andExpect(status().isOk()));
        assertThat(pagina.get("contenuto").findValuesAsText("titolo")).containsExactly("Di Anna", "Di Mario");

        // Chi non segue nessuno: elenco vuoto. Senza login: 401 (non "evento non trovato")
        JsonNode vuota = leggi(mvc.perform(get("/api/eventi/seguiti").with(come(anna))).andExpect(status().isOk()));
        assertThat(vuota.get("contenuto")).isEmpty();
        mvc.perform(get("/api/eventi/seguiti")).andExpect(status().isUnauthorized());
    }

    // ── Il mio profilo ──

    private org.springframework.test.web.servlet.ResultActions modifica(Account chi, Map<String, Object> corpo) throws Exception {
        return mvc.perform(patch("/api/me/profilo").with(come(chi)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corpo)));
    }

    @Test
    void siModificaIlProprioProfilo() throws Exception {
        modifica(mario, Map.of("username", "Mario.Nuovo", "nome", "  Mario R.  ", "bio", "Nuova bio", "link", "https://esempio.it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("mario.nuovo")) // sempre minuscolo
                .andExpect(jsonPath("$.nome").value("Mario R."))
                .andExpect(jsonPath("$.link").value("https://esempio.it"));
        mvc.perform(get("/api/profili/mario.nuovo")).andExpect(status().isOk());
        // I vecchi link (anche quelli nei QR già stampati) portano al suo profilo
        mvc.perform(get("/api/profili/mario.profilo")).andExpect(status().isOk()).andExpect(jsonPath("$.username").value("mario.nuovo"));
        mvc.perform(get("/api/profili/mario.profilo/eventi")).andExpect(status().isOk());
        mvc.perform(get("/api/profili/mario.profilo/recensioni")).andExpect(status().isOk());

        // I campi facoltativi lasciati vuoti si cancellano
        modifica(mario, Map.of("username", "mario.nuovo", "nome", "", "bio", "   "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").doesNotExist())
                .andExpect(jsonPath("$.bio").doesNotExist()).andExpect(jsonPath("$.link").doesNotExist());
    }

    @Test
    void controlliSullaModificaDelProfilo() throws Exception {
        modifica(mario, Map.of("username", "lucia.profilo")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("USERNAME_PRESO"));
        modifica(mario, Map.of("username", "admin")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));
        modifica(mario, Map.of("username", "a")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_NON_VALIDO"));
        modifica(mario, Map.of("username", "mario.profilo", "bio", "x".repeat(151))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campo").value("bio"));
        modifica(mario, Map.of("username", "mario.profilo", "link", "javascript:alert(1)")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
        modifica(mario, Map.of("username", "")).andExpect(status().isBadRequest());
        // Tenere il proprio username non è un conflitto
        modifica(mario, Map.of("username", "mario.profilo")).andExpect(status().isOk());
        // Senza login
        mvc.perform(patch("/api/me/profilo").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    /** Prima il vecchio nome era subito libero: chi lo prendeva riceveva le visite dei link e dei QR dell'altro. */
    @Test
    void ilVecchioUsernameRestaBloccatoPerTreMesi() throws Exception {
        modifica(mario, Map.of("username", "mario.nuovo")).andExpect(status().isOk());
        modifica(lucia, Map.of("username", "Mario.Profilo")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("USERNAME_PRESO"));
        mvc.perform(get("/api/auth/username-disponibile").param("username", "mario.profilo"))
                .andExpect(jsonPath("$.disponibile").value(false));
        // Lui invece può tornare indietro
        modifica(mario, Map.of("username", "mario.profilo")).andExpect(status().isOk());
        modifica(mario, Map.of("username", "mario.nuovo")).andExpect(status().isOk());

        // Passati i tre mesi il vecchio link funziona ancora, finché il nome non lo prende qualcun altro
        jdbc.update("update username_lasciato set lasciato_il = lasciato_il - interval '91 days'");
        mvc.perform(get("/api/profili/mario.profilo")).andExpect(jsonPath("$.username").value("mario.nuovo"));
        modifica(lucia, Map.of("username", "mario.profilo")).andExpect(status().isOk());
        mvc.perform(get("/api/profili/mario.profilo")).andExpect(jsonPath("$.username").value("mario.profilo"));
        mvc.perform(get("/api/profili/lucia.profilo")).andExpect(jsonPath("$.username").value("mario.profilo"));
    }

    @Test
    void nonSiCambiaUsernameDiContinuo() throws Exception {
        for (String nome : java.util.List.of("mario.due", "mario.tre", "mario.quattro")) {
            modifica(mario, Map.of("username", nome)).andExpect(status().isOk());
        }
        modifica(mario, Map.of("username", "mario.cinque")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("TROPPI_CAMBI_USERNAME")).andExpect(jsonPath("$.campo").value("username"));
        // Il resto del profilo si cambia lo stesso, e uno dei suoi vecchi nomi se lo può riprendere
        modifica(mario, Map.of("username", "mario.quattro", "bio", "Ciao")).andExpect(status().isOk());
        modifica(mario, Map.of("username", "mario.profilo")).andExpect(status().isOk());
    }

    @Test
    void nonSiPassaPerLoStaffDiFunder() throws Exception {
        for (String nome : java.util.List.of("FUNder", "FUNder Assistenza", "Staff ⭐", "FUN\u200Bder", "  Team\nAssistenza ")) {
            modifica(mario, Map.of("username", "mario.profilo", "nome", nome)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codice").value("NOME_RISERVATO")).andExpect(jsonPath("$.campo").value("nome"));
        }
        modifica(mario, Map.of("username", "funder.assistenza")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("USERNAME_RISERVATO"));
        modifica(mario, Map.of("username", "mario.profilo", "nome", "Pro Loco  di\nMilano")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Pro Loco di Milano"));
        // Chi gestisce il sito invece lo è davvero
        mario.setRuolo(com.funder.backend.account.Ruolo.ADMIN);
        accountRepository.saveAndFlush(mario);
        modifica(mario, Map.of("username", "funder.assistenza", "nome", "FUNder Assistenza")).andExpect(status().isOk());
    }

    // ── Foto profilo ──

    private org.springframework.test.web.servlet.ResultActions mandaFoto(Account chi, byte[] contenuto, String tipo) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/me/foto").file(new MockMultipartFile("foto", "io.png", tipo, contenuto))
                .with(come(chi)).with(csrf()));
    }

    @Test
    void laFotoProfiloSiCambiaESiToglie() throws Exception {
        JsonNode risposta = leggi(mandaFoto(mario, com.funder.backend.evento.FotoDiProvaPubblica.png(900, 900), "image/png")
                .andExpect(status().isOk()));
        String url = risposta.get("foto").asText();
        assertThat(url).startsWith("/media/profili/").endsWith(".jpg");
        mvc.perform(get("/api/profili/mario.profilo")).andExpect(jsonPath("$.foto").value(url));
        mvc.perform(get(url)).andExpect(status().isOk());

        mvc.perform(delete("/api/me/foto").with(come(mario)).with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.foto").doesNotExist());
    }

    @Test
    void laFotoProfiloDeveEssereVeraEPiccola() throws Exception {
        mandaFoto(mario, "non sono una foto".repeat(5).getBytes(), "image/png")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_NON_VALIDA"));
        mandaFoto(mario, new byte[3 * 1024 * 1024], "image/png")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("FOTO_TROPPO_GRANDE"));
        mvc.perform(multipart(HttpMethod.PUT, "/api/me/foto").with(csrf())).andExpect(status().isUnauthorized());
    }
}
