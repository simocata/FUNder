package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** I difetti trovati rileggendo il codice: ognuno ha qui la sua prova. */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class RevisioneTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired JdbcTemplate jdbc;

    Account anna;

    @BeforeEach
    void prepara() {
        anna = Account.nuovo("anna.revisione@funder.test", "hash", "anna.revisione", LocalDate.of(1990, 1, 1));
        anna.setEmailVerificata(true);
        accountRepository.saveAndFlush(anna);
    }

    private Evento evento(Instant inizio) {
        Evento e = new Evento(anna);
        e.setTitolo("Festa revisione");
        e.setLuogo("l");
        e.setIndirizzo("i");
        e.setLatitudine(45.0);
        e.setLongitudine(9.0);
        e.setInizio(inizio);
        return eventoRepository.saveAndFlush(e);
    }

    private static Instant tra(int giorni) {
        return Instant.now().plus(giorni, ChronoUnit.DAYS);
    }

    @Test
    void gliEventiDiUnAccountSospesoSpariscono() throws Exception {
        Evento e = evento(tra(2));
        String vicino = "/api/eventi?lat=45&lng=9&raggioKm=1";
        mvc.perform(get(vicino)).andExpect(jsonPath("$.contenuto[?(@.id == " + e.getId() + ")]").isNotEmpty());

        anna.setSospeso(true);
        accountRepository.saveAndFlush(anna);

        mvc.perform(get(vicino)).andExpect(jsonPath("$.contenuto[?(@.id == " + e.getId() + ")]").isEmpty());
        mvc.perform(get("/api/eventi")).andExpect(jsonPath("$.contenuto[?(@.id == " + e.getId() + ")]").isEmpty());
        mvc.perform(get("/api/eventi/" + e.getId())).andExpect(status().isNotFound());
        assertThat(eventoRepository.existsById(e.getId())).isTrue(); // non si cancella: torna se riattivato
    }

    @Test
    void numeriEDateImpossibiliNonFannoCrollareIlServer() throws Exception {
        mvc.perform(get("/api/eventi").param("pagina", "2147483647")).andExpect(status().isOk());
        mvc.perform(get("/api/eventi").param("pagina", "2147483647").param("lat", "45").param("lng", "9"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/eventi").param("lat", "NaN").param("lng", "9")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/eventi").param("dal", "+999999999-12-31T00:00:00Z")).andExpect(status().isBadRequest());
    }

    @Test
    void ilCarattereZeroVieneToltoENonDaErrore() throws Exception {
        mvc.perform(patch("/api/me/profilo").with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"anna.revisione\",\"nome\":\"a\\u0000b\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("ab"));
        // Nei parametri dell'indirizzo lo rifiuta il database: deve essere un 400, non un 500
        mvc.perform(get("/api/eventi").param("categorie", "a\u0000b")).andExpect(status().isBadRequest());
    }

    private ResultActions modifica(Evento evento, String titolo, Instant inizio, Instant fine) throws Exception {
        String json = """
                {"titolo":"%s","inizio":"%s","fine":%s,"luogo":"Altrove","indirizzo":"i",
                 "latitudine":45,"longitudine":9,"prezzo":0,"categorie":[1]}"""
                .formatted(titolo, inizio, fine == null ? "null" : "\"" + fine + "\"");
        return mvc.perform(multipart(HttpMethod.PUT, "/api/eventi/" + evento.getId())
                .file(new MockMultipartFile("evento", "", "application/json", json.getBytes()))
                .file(new MockMultipartFile("foto", "foto.png", "image/png", FotoDiProvaPubblica.png(400, 300)))
                .with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf()));
    }

    /** Altrimenti, con un altro titolo e un'altra data, un evento nuovo avrebbe già iscritti e recensioni. */
    @Test
    void unEventoFinitoSiCorreggeMaNonSiSposta() throws Exception {
        Evento vecchio = evento(tra(-10));
        Account luca = accountRepository.saveAndFlush(
                Account.nuovo("luca.revisione@funder.test", "hash", "luca.revisione", LocalDate.of(1990, 1, 1)));
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", luca.getId(), vecchio.getId());
        jdbc.update("update evento set iscrizioni_aperte = true where id = ?", vecchio.getId());

        modifica(vecchio, "Un altro", tra(3), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("EVENTO_FINITO")).andExpect(jsonPath("$.campo").value("inizio"));
        modifica(vecchio, "Un altro", vecchio.getInizio(), tra(3)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("EVENTO_FINITO")).andExpect(jsonPath("$.campo").value("fine"));
        // Il sito manda ore e minuti, senza i secondi: è la stessa data, quindi il resto si corregge. Senza avvisi.
        modifica(vecchio, "Titolo corretto", vecchio.getInizio().truncatedTo(ChronoUnit.MINUTES), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.titolo").value("Titolo corretto"));
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, luca.getId())).isZero();
    }
}
