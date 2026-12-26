package com.funder.backend.iscrizione;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.email.EmailDaInviare;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(PuliziaSessioni.class)
@Transactional
class IscrizioneTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired IscrizioneService servizio;
    @Autowired ApplicationEvents eventiRegistrati;

    private Account account(String username, String nome) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setNome(nome);
        accountRepository.saveAndFlush(a);
        jdbc.update("update account set email_verificata = true where id = ?", a.getId());
        return a;
    }

    private long evento(long organizzatore, Integer posti, String inizio) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, iscrizioni_aperte, posti_massimi)
                values (?, 'Laboratorio', %s, 'Sala', 'Via Roma 1', 45.46, 9.19, true, ?) returning id""".formatted(inizio),
                Long.class, organizzatore, posti);
    }

    private void iscrivi(Account chi, long evento, int persone) throws Exception {
        mvc.perform(iscrizione(chi, evento, persone)).andExpect(status().isNoContent());
    }

    private void disdici(Account chi, long evento) throws Exception {
        mvc.perform(delete("/api/eventi/" + evento + "/iscrizione").with(user(String.valueOf(chi.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());
    }

    private static MockHttpServletRequestBuilder iscrizione(Account chi, long evento, int persone) {
        return put("/api/eventi/" + evento + "/iscrizione").with(user(String.valueOf(chi.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"persone\":" + persone + "}");
    }

    private void controlla(Account chi, long evento, int occupati, int inAttesa, boolean miaInAttesa) throws Exception {
        mvc.perform(get("/api/eventi/" + evento + "/iscrizione").with(user(String.valueOf(chi.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.occupati").value(occupati)).andExpect(jsonPath("$.inAttesa").value(inAttesa))
                .andExpect(jsonPath("$.mia.inAttesa").value(miaInAttesa));
    }

    private String ultimaEmail() {
        return eventiRegistrati.stream(EmailDaInviare.class).reduce((a, b) -> b).orElseThrow().testo();
    }

    private long email() {
        return eventiRegistrati.stream(EmailDaInviare.class).count();
    }

    @Test
    void postiIllimitatiElencoECsv() throws Exception {
        Account organizza = account("organizza.i", "Org");
        Account anna = account("anna.i", "=CMD()");
        Account luca = account("luca.i", "Luca");
        long id = evento(organizza.getId(), null, "now() + interval '5 days'");

        mvc.perform(put("/api/eventi/" + id + "/iscrizione").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"persone\":1}"))
                .andExpect(status().isUnauthorized());
        iscrivi(anna, id, 3);
        iscrivi(luca, id, 1);
        iscrivi(luca, id, 2); // cambia il numero di persone, non crea un doppione
        mvc.perform(put("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(luca.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"persone\":11}")).andExpect(status().isBadRequest());
        assertThat(email()).isEqualTo(2); // una conferma a testa

        mvc.perform(get("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(luca.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.occupati").value(5)).andExpect(jsonPath("$.mia.persone").value(2))
                .andExpect(jsonPath("$.mia.inAttesa").value(false)).andExpect(jsonPath("$.iscritti").doesNotExist());
        mvc.perform(get("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(organizza.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.iscritti.length()").value(2));

        // Il CSV lo scarica solo chi organizza
        mvc.perform(get("/api/eventi/" + id + "/iscrizioni.csv").with(user(String.valueOf(luca.getId())).roles("UTENTE"))).andExpect(status().isForbidden());
        String csv = new String(mvc.perform(get("/api/eventi/" + id + "/iscrizioni.csv").with(user(String.valueOf(organizza.getId())).roles("UTENTE")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFNome;Username;Email;Persone;Stato;Iscritto il");
        assertThat(csv).contains("\"anna.i\";\"anna.i@funder.test\";3;Iscritto");
        assertThat(csv).contains("\"'=CMD()\""); // niente formule in Excel
    }

    @Test
    void senzaEmailConfermataNonCiSiIscriveENonPartonoEmail() throws Exception {
        Account organizza = account("organizza.v", "Org");
        Account finto = account("finto.v", "Finto");
        jdbc.update("update account set email_verificata = false where id = ?", finto.getId());
        long id = evento(organizza.getId(), 5, "now() + interval '5 days'");
        mvc.perform(put("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(finto.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"persone\":1}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("EMAIL_NON_VERIFICATA"));
        assertThat(email()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from iscrizione where evento_id = ?", Long.class, id)).isZero();
    }

    /** Prima bastava una persona in lista d'attesa e nessun altro riusciva più a iscriversi, nemmeno con posti liberi. */
    @Test
    void chiCiStaSiIscriveAncheSeQualcunoAspettaPiuPosti() throws Exception {
        Account organizza = account("organizza.j", "Org");
        Account anna = account("anna.j", "Anna");
        Account luca = account("luca.j", "Luca");
        Account mario = account("mario.j", "Mario");
        long id = evento(organizza.getId(), 3, "now() + interval '5 days'");

        iscrivi(anna, id, 2);
        iscrivi(luca, id, 2); // resta un posto solo: in attesa
        assertThat(ultimaEmail()).contains("resta un posto solo e tu ne hai chiesti 2");
        iscrivi(mario, id, 1); // il posto libero è suo: a Luca non basterebbe
        controlla(mario, id, 3, 1, false);
        // Anna non può passare a 3 persone: posti liberi non ce ne sono più
        mvc.perform(iscrizione(anna, id, 3)).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("POSTI_FINITI"));
        long prima = email();

        // Anna disdice: si liberano 2 posti e sale Luca
        disdici(anna, id);
        controlla(luca, id, 3, 0, false);
        assertThat(email() - prima).isEqualTo(1);
    }

    @Test
    void nonSiChiedonoPiuPostiDiQuelliCheEsistono() throws Exception {
        Account organizza = account("organizza.m", "Org");
        Account anna = account("anna.m", "Anna");
        long id = evento(organizza.getId(), 5, "now() + interval '5 days'");
        mvc.perform(iscrizione(anna, id, 6)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PERSONE_TROPPE"))
                .andExpect(jsonPath("$.messaggio").value("I posti in tutto sono 5: puoi iscrivere al massimo 5 persone"));
        assertThat(jdbc.queryForObject("select count(*) from iscrizione where evento_id = ?", Long.class, id)).isZero();
        assertThat(email()).isZero();
        iscrivi(anna, id, 5);
        controlla(anna, id, 5, 0, false);
    }

    /** Chi era rimasto in attesa per colpa della vecchia regola passa prima di chi arriva adesso. */
    @Test
    void chiAspettaECiStaPassaPrimaDiChiArriva() throws Exception {
        Account organizza = account("organizza.q", "Org");
        Account anna = account("anna.q", "Anna");
        Account luca = account("luca.q", "Luca");
        Account mario = account("mario.q", "Mario");
        long id = evento(organizza.getId(), 5, "now() + interval '5 days'");
        jdbc.update("insert into iscrizione (account_id, evento_id, persone, in_attesa, creato_il) values (?, ?, 10, true, now() - interval '2 hours')", anna.getId(), id);
        jdbc.update("insert into iscrizione (account_id, evento_id, persone, in_attesa, creato_il) values (?, ?, 4, true, now() - interval '1 hour')", luca.getId(), id);

        iscrivi(mario, id, 2);
        controlla(luca, id, 4, 2, false);
        controlla(mario, id, 4, 2, true);
        // Mario si accontenta di un posto: è libero, entra subito
        iscrivi(mario, id, 1);
        controlla(mario, id, 5, 1, false);
    }

    /** Prima, a evento finito, partiva "Si è liberato un posto" per qualcosa che non c'era più. */
    @Test
    void aEventoFinitoNonSiDisdiceENessunoSale() throws Exception {
        Account organizza = account("organizza.f", "Org");
        Account anna = account("anna.f", "Anna");
        Account luca = account("luca.f", "Luca");
        long id = evento(organizza.getId(), 1, "now() + interval '5 days'");
        iscrivi(anna, id, 1);
        iscrivi(luca, id, 1); // in attesa
        jdbc.update("update evento set inizio = now() - interval '7 hours' where id = ?", id); // senza fine: dura 6 ore
        long prima = email();
        mvc.perform(delete("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("EVENTO_FINITO"));
        jdbc.update("update evento set posti_massimi = 10 where id = ?", id);
        servizio.promuovi(id);
        assertThat(jdbc.queryForObject("select in_attesa from iscrizione where evento_id = ? and account_id = ?", Boolean.class, id, luca.getId())).isTrue();
        assertThat(email()).isEqualTo(prima);
    }

    @Test
    void seUnIscrittoEliminaLAccountSaleChiAspetta() throws Exception {
        Account organizza = account("organizza.e", "Org");
        Account anna = account("anna.e", "Anna");
        Account luca = account("luca.e", "Luca");
        jdbc.update("update account set password_hash = null where id = ?", anna.getId()); // entra con Google: basta scrivere ELIMINA
        accountRepository.findById(anna.getId()).ifPresent(a -> a.setPasswordHash(null));
        long id = evento(organizza.getId(), 1, "now() + interval '5 days'");
        iscrivi(anna, id, 1);
        iscrivi(luca, id, 1);
        mvc.perform(delete("/api/me").with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"conferma\":\"ELIMINA\"}")).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select in_attesa from iscrizione where evento_id = ? and account_id = ?", Boolean.class, id, luca.getId())).isFalse();
        assertThat(jdbc.queryForList("select testo from notifica where account_id = ?", String.class, luca.getId()))
                .singleElement().asString().startsWith("Si è liberato un posto");
    }

    @Test
    void chiOrganizzaNonOccupaUnPosto() throws Exception {
        Account organizza = account("organizza.o", "Org");
        long id = evento(organizza.getId(), 1, "now() + interval '5 days'");
        mvc.perform(put("/api/eventi/" + id + "/iscrizione").with(user(String.valueOf(organizza.getId())).roles("UTENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"persone\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("EVENTO_TUO"));
        // Chi si era iscritto quando si poteva, può ancora togliersi
        jdbc.update("insert into iscrizione (account_id, evento_id, persone) values (?, ?, 1)", organizza.getId(), id);
        disdici(organizza, id);
        assertThat(jdbc.queryForObject("select count(*) from iscrizione where evento_id = ?", Long.class, id)).isZero();
    }

    @Test
    void togliereLIscrizioneChiedeConfermaEAvvisa() throws Exception {
        Account organizza = account("organizza.t", "Org");
        Account anna = account("anna.t", "Anna");
        long id = evento(organizza.getId(), 5, "now() + interval '5 days'");
        servizio.chiudi(id, false); // nessun iscritto: niente da chiedere
        iscrivi(anna, id, 2);
        long prima = email();
        assertThatThrownBy(() -> servizio.chiudi(id, false)).hasMessageContaining("C'è già un'iscrizione");
        assertThat(jdbc.queryForObject("select count(*) from iscrizione where evento_id = ?", Long.class, id)).isEqualTo(1);
        servizio.chiudi(id, true);
        assertThat(jdbc.queryForObject("select count(*) from iscrizione where evento_id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, anna.getId())).isEqualTo(1);
        assertThat(email() - prima).isEqualTo(1);
        assertThat(eventiRegistrati.stream(EmailDaInviare.class).reduce((a, b) -> b).orElseThrow().testo())
                .contains("la tua non vale più").doesNotContain("Per disdire");
    }

    @Test
    void iPostiNonScendonoSottoGliIscritti() throws Exception {
        Account organizza = account("organizza.p", "Org");
        Account anna = account("anna.p", "Anna");
        long id = evento(organizza.getId(), 5, "now() + interval '5 days'");
        iscrivi(anna, id, 4);
        assertThatThrownBy(() -> servizio.controllaNuoviPosti(id, 3)).hasMessageContaining("Ci sono già 4 persone iscritte");
        servizio.controllaNuoviPosti(id, 4);
        servizio.controllaNuoviPosti(id, null); // senza limite va sempre bene
        jdbc.update("update evento set posti_massimi = 2 where id = ?", id); // rimasto così da prima: si può comunque correggere il resto
        servizio.controllaNuoviPosti(id, 2);
        servizio.controllaNuoviPosti(id, 3);
    }

    @Test
    void promemoriaAgliIscrittiERiepilogoAChiOrganizza() throws Exception {
        Account organizza = account("organizza.k", "Org");
        Account anna = account("anna.k", "Anna");
        long vicino = evento(organizza.getId(), null, "now() + interval '10 hours'");
        long lontano = evento(organizza.getId(), null, "now() + interval '5 days'");
        iscrivi(anna, vicino, 2);
        iscrivi(anna, lontano, 1);
        long prima = email();

        servizio.inviaPromemoria();
        assertThat(email() - prima).isEqualTo(2); // Anna e chi organizza, solo per l'evento di domani
        servizio.inviaPromemoria();
        assertThat(email() - prima).isEqualTo(2); // una volta sola
        assertThat(eventiRegistrati.stream(EmailDaInviare.class).filter(e -> e.oggetto().startsWith("Riepilogo")).findFirst().orElseThrow().testo())
                .contains("2 persone in tutto");
    }

    @Test
    void chiHaSpentoIPromemoriaNonRiceveLEmail() throws Exception {
        Account organizza = account("organizza.sp", "Org");
        Account anna = account("anna.sp", "Anna");
        Account luca = account("luca.sp", "Luca");
        long id = evento(organizza.getId(), null, "now() + interval '10 hours'");
        iscrivi(anna, id, 1);
        iscrivi(luca, id, 1);
        jdbc.update("update account set avvisi_promemoria = false where id = ?", anna.getId());

        servizio.inviaPromemoria();
        assertThat(eventiRegistrati.stream(EmailDaInviare.class).filter(e -> e.oggetto().startsWith("Promemoria")))
                .extracting(EmailDaInviare::destinatario).containsExactly("luca.sp@funder.test");
        // Resta iscritta: chi organizza la conta
        assertThat(eventiRegistrati.stream(EmailDaInviare.class).filter(e -> e.oggetto().startsWith("Riepilogo")).findFirst().orElseThrow().testo())
                .contains("2 persone in tutto").contains("@anna.sp");
    }
}
