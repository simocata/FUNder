package com.funder.backend.recensioni;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Recensioni: chi era iscritto o ha risposto al sondaggio le scrive, tutti vedono la media sull'evento e sul profilo. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class RecensioniTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired RecensioniService servizio;

    private Account account(String username) {
        Account a = accountRepository.saveAndFlush(
                Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1)));
        jdbc.update("update account set email_verificata = true where id = ?", a.getId());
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

    private void ciVa(Account a, long evento) {
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI')", a.getId(), evento);
    }

    private static String voto(int stelle, String testo) {
        return testo == null ? "{\"voto\":" + stelle + "}" : "{\"voto\":" + stelle + ",\"testo\":\"" + testo + "\"}";
    }

    @Test
    void chiCeraVotaETuttiVedonoLaMedia() throws Exception {
        Account circolo = account("circolo.rv");
        Account anna = account("anna.rv");
        Account luca = account("luca.rv");
        long id = evento(circolo.getId(), "Concerto", "now() - interval '1 day'");
        ciVa(anna, id);
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", luca.getId(), id);
        String url = "/api/eventi/" + id + "/recensione";

        mvc.perform(get("/api/eventi/" + id + "/recensioni").with(come(anna)))
                .andExpect(jsonPath("$.possoVotare").value(true))
                .andExpect(jsonPath("$.finito").value(true))
                .andExpect(jsonPath("$.riepilogo.totale").value(0));

        mvc.perform(put(url).with(come(anna)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(voto(5, "Bellissimo!")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mia.voto").value(5))
                .andExpect(jsonPath("$.elenco[0].testo").value("Bellissimo!"));
        mvc.perform(put(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(voto(4, null)))
                .andExpect(status().isOk());
        // Cambiare il voto non ne aggiunge un altro
        mvc.perform(put(url).with(come(luca)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(voto(3, "  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riepilogo.totale").value(2))
                .andExpect(jsonPath("$.riepilogo.media").value(4.0))
                .andExpect(jsonPath("$.riepilogo.conteggi[2]").value(1))
                .andExpect(jsonPath("$.riepilogo.conteggi[4]").value(1));

        // Senza account si legge
        mvc.perform(get("/api/eventi/" + id + "/recensioni"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riepilogo.media").value(4.0))
                .andExpect(jsonPath("$.possoVotare").value(false))
                .andExpect(jsonPath("$.mia").doesNotExist());
        // Sul profilo di chi organizza: media e voti con le parole
        mvc.perform(get("/api/profili/circolo.rv/recensioni"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riepilogo.totale").value(2))
                .andExpect(jsonPath("$.ultime.length()").value(1))
                .andExpect(jsonPath("$.ultime[0].evento.titolo").value("Concerto"));

        mvc.perform(delete(url).with(come(anna)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riepilogo.totale").value(1))
                .andExpect(jsonPath("$.mia").doesNotExist());
    }

    @Test
    void regole() throws Exception {
        Account circolo = account("circolo.rr");
        Account estraneo = account("estraneo.rr");
        Account attesa = account("attesa.rr");
        Account anna = account("anna.rr");
        long finito = evento(circolo.getId(), "Ieri", "now() - interval '1 day'");
        long futuro = evento(circolo.getId(), "Domani", "now() + interval '1 day'");
        long vecchio = evento(circolo.getId(), "Tanto tempo fa", "now() - interval '40 days'");
        jdbc.update("insert into iscrizione (account_id, evento_id, in_attesa) values (?, ?, true)", attesa.getId(), finito);
        ciVa(anna, futuro);
        ciVa(anna, vecchio);

        mvc.perform(put("/api/eventi/" + finito + "/recensione").with(come(estraneo)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(voto(5, null))).andExpect(status().isForbidden());
        mvc.perform(put("/api/eventi/" + finito + "/recensione").with(come(attesa)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(voto(5, null))).andExpect(status().isForbidden());
        mvc.perform(put("/api/eventi/" + finito + "/recensione").with(come(circolo)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(voto(5, null))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/eventi/" + futuro + "/recensione").with(come(anna)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(voto(5, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("NON_ANCORA_FINITO"));
        mvc.perform(put("/api/eventi/" + vecchio + "/recensione").with(come(anna)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(voto(5, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("TROPPO_TARDI"));
        mvc.perform(put("/api/eventi/" + finito + "/recensione").with(come(anna)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(voto(6, null))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/eventi/" + finito + "/recensione").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(voto(5, null))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/eventi/999999/recensioni")).andExpect(status().isNotFound());
        mvc.perform(get("/api/profili/nessuno.rr/recensioni")).andExpect(status().isNotFound());
    }

    @Test
    void avvisoAFineEventoUnaVoltaAIscrittiEAChiHaRispostoAlSondaggio() {
        Account circolo = account("circolo.ra");
        Account anna = account("anna.ra");
        Account forse = account("forse.ra");
        Account nonPosso = account("nonposso.ra");
        Account iscritta = account("iscritta.ra");
        long finito = evento(circolo.getId(), "Festa", "now() - interval '7 hours'"); // senza fine: dura 6 ore
        long inCorso = evento(circolo.getId(), "Adesso", "now() - interval '5 hours'");
        ciVa(anna, finito);
        ciVa(anna, inCorso);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'FORSE')", forse.getId(), finito);
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'NO')", nonPosso.getId(), finito);
        jdbc.update("insert into iscrizione (account_id, evento_id) values (?, ?)", iscritta.getId(), finito);

        servizio.avvisaFineEvento();
        servizio.avvisaFineEvento();

        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, anna.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select testo from notifica where account_id = ?", String.class, anna.getId()))
                .isEqualTo("«Festa» è finito: lascia una recensione");
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id = ?", Long.class, iscritta.getId())).isEqualTo(1);
        // Chi non può lasciare una recensione non riceve l'invito a scriverla
        assertThat(jdbc.queryForObject("select count(*) from notifica where account_id in (?, ?, ?)", Long.class,
                forse.getId(), nonPosso.getId(), circolo.getId())).isZero();
    }

    @Test
    void chiHaRispostoForseONonHaConfermatoLEmailNonVota() throws Exception {
        Account circolo = account("circolo.rf");
        Account forse = account("forse.rf");
        Account finta = account("finta.rf");
        jdbc.update("update account set email_verificata = false where id = ?", finta.getId());
        long id = evento(circolo.getId(), "Ieri", "now() - interval '1 day'");
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'FORSE')", forse.getId(), id);
        ciVa(finta, id);
        for (Account chi : java.util.List.of(forse, finta)) {
            mvc.perform(get("/api/eventi/" + id + "/recensioni").with(come(chi))).andExpect(jsonPath("$.possoVotare").value(false));
            mvc.perform(put("/api/eventi/" + id + "/recensione").with(come(chi)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(voto(1, null)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codice").value(chi == forse ? "NON_C_ERI" : "EMAIL_NON_VERIFICATA"));
        }
        jdbc.update("update account set email_verificata = true where id = ?", finta.getId());
        mvc.perform(get("/api/eventi/" + id + "/recensioni").with(come(finta))).andExpect(jsonPath("$.possoVotare").value(true));
    }
}
