package com.funder.backend.profilo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.evento.FotoDiProvaPubblica;
import com.funder.backend.foto.ArchivioDisco;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Eliminare l'account (GDPR). NON transazionale: i file si cancellano dopo il commit, serve il database vero.
 */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class EliminazioneAccountTest {

    private static final String PASSWORD = "password-giusta-123";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired ArchivioDisco archivio;

    Account mario;
    Account lucia;

    @BeforeEach
    void prepara() {
        pulisci();
        mario = nuovo("elimina.mario");
        lucia = nuovo("elimina.lucia");
    }

    @AfterEach
    void pulisci() {
        for (String email : List.of("elimina.mario@funder.test", "elimina.lucia@funder.test")) {
            accountRepository.findByEmail(email).ifPresent(a -> {
                jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
                accountRepository.delete(a);
            });
        }
    }

    private Account nuovo(String username) {
        Account a = Account.nuovo(username + "@funder.test", passwordEncoder.encode(PASSWORD), username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        return accountRepository.saveAndFlush(a);
    }

    private Path file(String url) {
        return archivio.base().resolve(url.substring("/media/".length()));
    }

    @Test
    void eliminandoLAccountSparisceTuttoCompresiIFile() throws Exception {
        // Mario ha una foto profilo e un evento con una foto; Lucia lo segue
        JsonNode profilo = json.readTree(mvc.perform(multipart(HttpMethod.PUT, "/api/me/foto")
                        .file(new MockMultipartFile("foto", "io.png", "image/png", FotoDiProvaPubblica.png(300, 300)))
                        .with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        Path fotoProfilo = file(profilo.get("foto").asText());

        Long musica = jdbc.queryForObject("select id from categoria where slug = 'musica'", Long.class);
        Map<String, Object> corpo = Map.of("titolo", "Evento di Mario", "inizio", Instant.now().plus(2, ChronoUnit.DAYS).toString(),
                "luogo", "l", "indirizzo", "i", "latitudine", 45.0, "longitudine", 9.0, "prezzo", 0, "categorie", List.of(musica));
        JsonNode evento = json.readTree(mvc.perform(multipart("/api/eventi")
                        .file(new MockMultipartFile("evento", "", "application/json", json.writeValueAsBytes(corpo)))
                        .file(new MockMultipartFile("foto", "a.png", "image/png", FotoDiProvaPubblica.png(300, 300)))
                        .with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        Path fotoEvento = file(evento.get("foto").get(0).get("url").asText());
        mvc.perform(post("/api/profili/elimina.mario/segui").with(user(String.valueOf(lucia.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(fotoProfilo).exists();
        assertThat(fotoEvento).exists();

        // Password sbagliata: non succede niente
        mvc.perform(delete("/api/me").with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\": \"sbagliata\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("PASSWORD_ERRATA"));
        assertThat(accountRepository.findByUsername("elimina.mario").isPresent()).isTrue();
        assertThat(fotoProfilo).exists();
        // Senza password nel corpo
        mvc.perform(delete("/api/me").with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        // Senza login
        mvc.perform(delete("/api/me").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"password\": \"x\"}"))
                .andExpect(status().isUnauthorized());

        // Password giusta: tutto sparisce
        mvc.perform(delete("/api/me").with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isNoContent());

        assertThat(accountRepository.findByUsername("elimina.mario").isPresent()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from evento where id = ?", Integer.class, evento.get("id").asLong())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from foto where evento_id = ?", Integer.class, evento.get("id").asLong())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from segue where seguito_id = ?", Integer.class, mario.getId())).isZero();
        assertThat(fotoProfilo).doesNotExist();
        assertThat(fotoEvento).doesNotExist();
        // Lucia è ancora lì
        assertThat(accountRepository.findByUsername("elimina.lucia").isPresent()).isTrue();
    }

    /** Chi si era iscritto deve saperlo: altrimenti si presenterebbe a un evento che non c'è più. */
    @Test
    void chiSiEraIscrittoVieneAvvisatoSoloPerGliEventiNonFiniti() throws Exception {
        for (String quando : List.of("+ interval '3 days'", "- interval '3 days'")) {
            Long id = jdbc.queryForObject("""
                    insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte)
                    values (?, 'Evento %s', now() %s, 'l', 'i', 45, 9, true) returning id"""
                    .formatted(quando.charAt(0) == '+' ? "futuro" : "passato", quando), Long.class, mario.getId());
            jdbc.update("insert into iscrizione (evento_id, account_id, persone) values (?, ?, 1)", id, lucia.getId());
        }
        mvc.perform(delete("/api/me").with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForList("select testo from notifica where account_id = ?", String.class, lucia.getId()))
                .singleElement().asString().contains("Evento futuro").contains("cancellato");
    }
}
