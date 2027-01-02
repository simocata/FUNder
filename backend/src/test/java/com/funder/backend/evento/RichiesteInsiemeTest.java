package com.funder.backend.evento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

/**
 * Due clic sul bottone, o la connessione lenta: la stessa richiesta arriva più volte nello stesso istante.
 * NON transazionale: ogni richiesta deve avere la sua transazione, come sul sito.
 */
@SpringBootTest(properties = "funder.media.cartella=target/media-test")
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class RichiesteInsiemeTest {

    private static final int QUANTE = 6;

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    Account mario;
    Account lucia;

    @BeforeEach
    void prepara() {
        pulisci();
        mario = nuovo("insieme.mario");
        lucia = nuovo("insieme.lucia");
    }

    @AfterEach
    void pulisci() {
        for (String email : List.of("insieme.mario@funder.test", "insieme.lucia@funder.test")) {
            accountRepository.findByEmail(email).ifPresent(accountRepository::delete);
        }
    }

    private Account nuovo(String username) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        return accountRepository.saveAndFlush(a);
    }

    /** Fa partire le richieste tutte insieme e restituisce le risposte (200, 409...). */
    private List<Integer> tutteInsieme(IntFunction<RequestBuilder> richiesta) throws Exception {
        ExecutorService squadra = Executors.newFixedThreadPool(QUANTE);
        CountDownLatch via = new CountDownLatch(1);
        List<Future<Integer>> risultati = new ArrayList<>();
        for (int i = 0; i < QUANTE; i++) {
            RequestBuilder r = richiesta.apply(i);
            risultati.add(squadra.submit(() -> {
                via.await();
                return mvc.perform(r).andReturn().getResponse().getStatus();
            }));
        }
        via.countDown();
        List<Integer> stati = new ArrayList<>();
        for (Future<Integer> risultato : risultati) {
            stati.add(risultato.get(20, TimeUnit.SECONDS));
        }
        squadra.shutdown();
        return stati;
    }

    private RequestBuilder pubblica(String titolo, Instant quando) {
        Long musica = jdbc.queryForObject("select id from categoria where slug = 'musica'", Long.class);
        String corpo = """
                {"titolo": "%s", "inizio": "%s", "luogo": "Sala", "indirizzo": "Via Roma 1", "latitudine": 45.46,
                 "longitudine": 9.19, "prezzo": 0, "categorie": [%d]}""".formatted(titolo, quando, musica);
        return multipart("/api/eventi").file(new MockMultipartFile("evento", "", "application/json", corpo.getBytes()))
                .file(new MockMultipartFile("foto", "a.png", "image/png", FotoDiProvaPubblica.png(300, 300)))
                .with(user(String.valueOf(mario.getId())).roles("UTENTE")).with(csrf());
    }

    private long quantiEventi() {
        return jdbc.queryForObject("select count(*) from evento where organizzatore_id = ?", Long.class, mario.getId());
    }

    @Test
    void loStessoEventoNasceUnaVoltaSola() throws Exception {
        Instant quando = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        List<Integer> stati = tutteInsieme(i -> pubblica("Concerto", quando));
        assertThat(stati).as("risposte: %s", stati).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(quantiEventi()).isEqualTo(1);
    }

    /** Il limite degli eventi attivi vale anche se le richieste arrivano insieme (ne restano due). */
    @Test
    void ilLimiteDegliEventiAttiviNonSiSupera() throws Exception {
        for (int i = 0; i < EventoService.MAX_EVENTI_ATTIVI - 2; i++) {
            jdbc.update("""
                    insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine)
                    values (?, ?, now() + interval '2 days', 'l', 'i', 45, 9)""", mario.getId(), "Riempi " + i);
        }
        Instant quando = Instant.now().plus(3, ChronoUnit.DAYS);
        List<Integer> stati = tutteInsieme(i -> pubblica("Diverso " + i, quando));
        assertThat(stati.stream().filter(s -> s == 201).count()).as("risposte: %s", stati).isEqualTo(2);
        assertThat(quantiEventi()).isEqualTo(EventoService.MAX_EVENTI_ATTIVI);
    }

    @Test
    void loStessoCommentoRestaUnoSolo() throws Exception {
        long evento = jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine)
                values (?, 'Concerto', now() + interval '2 days', 'l', 'i', 45, 9) returning id""", Long.class, mario.getId());
        List<Integer> stati = tutteInsieme(i -> post("/api/eventi/" + evento + "/domande")
                .with(user(String.valueOf(lucia.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"testo\": \"C'è parcheggio?\"}"));
        assertThat(stati).as("risposte: %s", stati).containsOnly(200, 409).containsOnlyOnce(200);
        assertThat(jdbc.queryForObject("select count(*) from domanda where evento_id = ?", Long.class, evento)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, mario.getId())).isEqualTo(1);
    }
}
