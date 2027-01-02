package com.funder.backend.avvisi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.email.EmailDaInviare;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Avvisi (campanella ed email), "chi ci va", messaggio agli iscritti, check-in e le novità dei profili. */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(PuliziaSessioni.class)
@Transactional
class AvvisiTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired AvvisiService avvisi;
    @Autowired ApplicationEvents eventiRegistrati;

    private Account account(String username, boolean emailVerificata) {
        Account a = accountRepository.saveAndFlush(
                Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1)));
        jdbc.update("update account set email_verificata = ? where id = ?", emailVerificata, a.getId());
        return a;
    }

    private static RequestPostProcessor come(Account a) {
        return user(String.valueOf(a.getId())).roles("UTENTE");
    }

    private long evento(long organizzatore, String titolo, String inizio) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte, chiedi_partecipazione)
                values (?, ?, %s, 'Sala', 'Via Roma 1', 45.46, 9.19, true, false) returning id""".formatted(inizio),
                Long.class, organizzatore, titolo);
    }

    private void segue(Account chi, Account seguito) {
        // Con la campanella accesa: senza, seguire non manda avvisi (vedi CampanellaTest)
        jdbc.update("insert into segue (seguace_id, seguito_id, campanella) values (?, ?, true)", chi.getId(), seguito.getId());
    }

    private long email() {
        return eventiRegistrati.stream(EmailDaInviare.class).count();
    }

    @Test
    void nuovoEventoArrivaAChiSegueEmailSoloAChiLaVuole() throws Exception {
        Account organizza = account("organizza.av", true);
        Account anna = account("anna.av", true);
        Account luca = account("luca.av", true);
        Account sara = account("sara.av", false); // email non confermata: solo campanella
        segue(anna, organizza);
        segue(luca, organizza);
        segue(sara, organizza);
        jdbc.update("update account set avvisi_nuovi_eventi = false where id = ?", luca.getId());
        long id = evento(organizza.getId(), "Concerto nel cortile", "now() + interval '5 days'");

        avvisi.nuoviEventi(organizza.getId(), List.of(id));

        assertThat(avvisi.conta(anna.getId())).isEqualTo(1);
        assertThat(avvisi.conta(luca.getId())).isEqualTo(1);
        assertThat(avvisi.conta(sara.getId())).isEqualTo(1);
        assertThat(avvisi.conta(organizza.getId())).isZero();
        assertThat(email()).isEqualTo(1);
        assertThat(eventiRegistrati.stream(EmailDaInviare.class).findFirst().orElseThrow().destinatario())
                .isEqualTo("anna.av@funder.test");

        mvc.perform(get("/api/me/notifiche").with(come(anna)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nonLette").value(1))
                .andExpect(jsonPath("$.elenco[0].link").value("/eventi/" + id))
                .andExpect(jsonPath("$.elenco[0].testo").value(org.hamcrest.Matchers.containsString("Concerto nel cortile")));
        mvc.perform(post("/api/me/notifiche/lette").with(come(anna)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/me/notifiche").with(come(anna))).andExpect(jsonPath("$.nonLette").value(0));
        mvc.perform(get("/api/me/notifiche")).andExpect(status().isUnauthorized());
    }

    @Test
    void cambioECancellazioneAvvisanoGliInteressati() throws Exception {
        Account organizza = account("organizza.ca", true);
        Account iscritta = account("iscritta.ca", true);
        Account cuore = account("cuore.ca", true);
        Account forse = account("forse.ca", true);
        Account estraneo = account("estraneo.ca", true);
        long id = evento(organizza.getId(), "Mercatino", "now() + interval '5 days'");
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", iscritta.getId(), id);
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", cuore.getId(), id);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'FORSE')", forse.getId(), id);

        avvisi.eventoCambiato(id, "ora è in Piazza Duomo");
        assertThat(avvisi.conta(iscritta.getId())).isEqualTo(1);
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(1);
        assertThat(avvisi.conta(forse.getId())).isEqualTo(1);
        assertThat(avvisi.conta(estraneo.getId())).isZero();

        mvc.perform(delete("/api/eventi/" + id).with(come(organizza)).with(csrf())).andExpect(status().isNoContent());
        assertThat(avvisi.conta(iscritta.getId())).isEqualTo(2);
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(2);
        assertThat(avvisi.campanella(cuore.getId()).elenco().getFirst().testo()).contains("cancellato");
        assertThat(email()).isEqualTo(6);
    }

    @Test
    void spostandoLEventoIlPromemoriaRiparteUnaVoltaSola() {
        Account organizza = account("organizza.sp", true);
        Account cuore = account("cuore.sp", true);
        long id = evento(organizza.getId(), "Mercatino", "now() + interval '10 hours'");
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", cuore.getId(), id);
        avvisi.promemoria();
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(1);

        // Spostato di poche ore: la data nuova è già nell'avviso del cambiamento, il promemoria non si ripete
        jdbc.update("update evento set inizio = now() + interval '12 hours' where id = ?", id);
        avvisi.dataSpostata(id);
        avvisi.promemoria();
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(1);

        // Spostato alla settimana dopo: il giorno prima il promemoria arriva di nuovo
        jdbc.update("update evento set inizio = now() + interval '7 days' where id = ?", id);
        avvisi.dataSpostata(id);
        avvisi.promemoria();
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(1);
        jdbc.update("update evento set inizio = now() + interval '20 hours' where id = ?", id);
        avvisi.promemoria();
        avvisi.promemoria();
        assertThat(avvisi.conta(cuore.getId())).isEqualTo(2);
    }

    /** Un evento pubblicato la mattina per la sera stessa non è «Domani». */
    @Test
    void ilPromemoriaDiceOggiODomani() {
        Instant mattina = Instant.parse("2026-12-24T09:00:00Z"); // le 10 in Italia
        assertThat(AvvisiService.oggiODomani(Instant.parse("2026-12-24T20:00:00Z"), mattina)).isEqualTo("Oggi");
        assertThat(AvvisiService.oggiODomani(Instant.parse("2026-12-25T08:30:00Z"), mattina)).isEqualTo("Domani");
        // Conta il giorno in Italia: le 23:30 UTC del 24 qui sono già le 00:30 del 25
        assertThat(AvvisiService.oggiODomani(Instant.parse("2026-12-24T22:30:00Z"), mattina)).isEqualTo("Oggi");
        assertThat(AvvisiService.oggiODomani(Instant.parse("2026-12-24T23:30:00Z"), mattina)).isEqualTo("Domani");
    }

    @Test
    void ilPromemoriaNonVaAChiESoloInListaDAttesa() {
        Account organizza = account("organizza.la", true);
        Account dentro = account("dentro.la", true);
        Account aspetta = account("aspetta.la", true);
        long id = evento(organizza.getId(), "Laboratorio", "now() + interval '10 hours'");
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", dentro.getId(), id);
        jdbc.update("insert into iscrizione (account_id, evento_id, in_attesa) values (?, ?, true)", aspetta.getId(), id);

        String giorno = AvvisiService.oggiODomani(Instant.now().plus(Duration.ofHours(10)), Instant.now());
        avvisi.promemoria();
        assertThat(avvisi.campanella(dentro.getId()).elenco()).singleElement()
                .satisfies(n -> assertThat(n.testo()).startsWith(giorno + ": «Laboratorio»"));
        assertThat(avvisi.conta(aspetta.getId())).isZero();
    }

    @Test
    void chiCiVaMostraSoloLeFacceDiChiLoHaScelto() throws Exception {
        Account organizza = account("organizza.cv", true);
        Account anna = account("anna.cv", true);
        Account luca = account("luca.cv", true);
        long id = evento(organizza.getId(), "Festa", "now() + interval '5 days'");
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI')", anna.getId(), id);
        jdbc.update("insert into iscrizione (account_id, evento_id, persone) values (?, ?, 2)", luca.getId(), id);
        jdbc.update("update account set mostra_partecipazioni = true where id = ?", luca.getId());

        mvc.perform(get("/api/eventi/" + id + "/chi-ci-va"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totale").value(3))
                .andExpect(jsonPath("$.persone.length()").value(1))
                .andExpect(jsonPath("$.persone[0].username").value("luca.cv"));
        mvc.perform(get("/api/eventi/" + id)).andExpect(jsonPath("$.ciVanno").value(3)).andExpect(jsonPath("$.postiOccupati").value(2));
        mvc.perform(get("/api/eventi/999999999/chi-ci-va")).andExpect(status().isNotFound());
    }

    @Test
    void messaggioAgliIscrittiSoloDaChiOrganizza() throws Exception {
        Account organizza = account("organizza.ms", true);
        Account anna = account("anna.ms", true);
        Account luca = account("luca.ms", false);
        Account estraneo = account("estraneo.ms", true);
        long id = evento(organizza.getId(), "Cena sociale", "now() + interval '5 days'");
        jdbc.update("insert into iscrizione (account_id, evento_id, in_attesa) values (?, ?, true)", anna.getId(), id);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI')", luca.getId(), id);

        mvc.perform(post("/api/eventi/" + id + "/messaggio").with(come(estraneo)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"testo\":\"Ciao\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/eventi/" + id + "/messaggio").with(come(organizza)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"testo\":\"  \"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/eventi/" + id + "/messaggio").with(come(organizza)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"testo\":\"Ci spostiamo al coperto\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destinatari").value(2));
        assertThat(avvisi.campanella(anna.getId()).elenco().getFirst().testo()).contains("Ci spostiamo al coperto");
        assertThat(avvisi.conta(luca.getId())).isEqualTo(1);
        assertThat(email()).isEqualTo(1); // luca non ha confermato l'email
    }

    @Test
    void checkInDiChiOrganizza() throws Exception {
        Account organizza = account("organizza.ck", true);
        Account anna = account("anna.ck", true);
        long id = evento(organizza.getId(), "Laboratorio", "now() + interval '1 hour'");
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", anna.getId(), id);
        String indirizzo = "/api/eventi/" + id + "/iscrizioni/anna.ck/presente";

        mvc.perform(put(indirizzo).with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"presente\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(indirizzo).with(come(organizza)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"presente\":true}"))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select presente from iscrizione where evento_id = ?", Boolean.class, id)).isTrue();
        mvc.perform(get("/api/eventi/" + id + "/iscrizione").with(come(organizza)))
                .andExpect(jsonPath("$.iscritti[0].presente").value(true));
        mvc.perform(put("/api/eventi/" + id + "/iscrizioni/nessuno.ck/presente").with(come(organizza)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"presente\":true}")).andExpect(status().isNotFound());
    }

    @Test
    void profiloConElenchiPassatiEScelteSugliAvvisi() throws Exception {
        Account organizza = account("organizza.pr", true);
        Account anna = account("anna.pr", true);
        segue(anna, organizza);
        evento(organizza.getId(), "Futuro", "now() + interval '3 days'");
        long passato = evento(organizza.getId(), "Passato", "now() - interval '3 days'");

        mvc.perform(get("/api/profili/organizza.pr"))
                .andExpect(jsonPath("$.eventiPubblicati").value(2))
                .andExpect(jsonPath("$.copertina").doesNotExist());
        mvc.perform(get("/api/profili/organizza.pr/seguaci"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("anna.pr"));
        mvc.perform(get("/api/profili/anna.pr/seguiti")).andExpect(jsonPath("$[0].username").value("organizza.pr"));
        mvc.perform(get("/api/profili/organizza.pr/passati"))
                .andExpect(jsonPath("$.contenuto.length()").value(1))
                .andExpect(jsonPath("$.contenuto[0].id").value(passato));

        mvc.perform(patch("/api/me/avvisi").with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"riepilogo\":false,\"mostraPartecipazioni\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avvisiRiepilogo").value(false))
                .andExpect(jsonPath("$.avvisiNuoviEventi").value(true))
                .andExpect(jsonPath("$.mostraPartecipazioni").value(true));
        mvc.perform(patch("/api/me/avvisi").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void popolariPerTuttiPerTeSoloConLogin() throws Exception {
        Account anna = account("anna.pt", true);
        mvc.perform(get("/api/eventi/popolari")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/me/per-te")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/per-te").with(come(anna))).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }
}
