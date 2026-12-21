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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** I difetti trovati rileggendo il codice: ognuno ha qui la sua prova. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class RevisioneTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired EventoRepository eventoRepository;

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

    @Test
    void spostareNelFuturoUnEventoFinitoNonAggiraIlLimite() throws Exception {
        for (int i = 0; i < EventoService.MAX_EVENTI_ATTIVI; i++) {
            evento(tra(2));
        }
        Evento vecchio = evento(tra(-10));
        String json = """
                {"titolo":"Di nuovo","inizio":"%s","luogo":"l","indirizzo":"i",
                 "latitudine":45,"longitudine":9,"prezzo":0,"categorie":[1]}""".formatted(tra(3));

        mvc.perform(multipart(HttpMethod.PUT, "/api/eventi/" + vecchio.getId())
                        .file(new MockMultipartFile("evento", "", "application/json", json.getBytes()))
                        .with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("TROPPI_EVENTI"));
    }
}
