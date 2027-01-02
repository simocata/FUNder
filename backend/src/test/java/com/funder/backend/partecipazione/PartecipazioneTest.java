package com.funder.backend.partecipazione;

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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
@Transactional
class PartecipazioneTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Account account(String username) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        return accountRepository.saveAndFlush(a);
    }

    private long evento(long organizzatore, boolean chiedi, String inizio) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, chiedi_partecipazione)
                values (?, 'Serata', %s, 'Bar', 'Via Roma 1', 45.46, 9.19, ?) returning id""".formatted(inizio),
                Long.class, organizzatore, chiedi);
    }

    private static String risposta(String valore) {
        return "{\"risposta\":\"" + valore + "\"}";
    }

    @Test
    void rispondereCambiareERitirare() throws Exception {
        Account organizza = account("organizza.p");
        Account anna = account("anna.p");
        Account luca = account("luca.p");
        long id = evento(organizza.getId(), true, "now() + interval '2 days'");
        String url = "/api/eventi/" + id + "/partecipazione";

        // Da visitatore: si vedono i numeri, non i nomi, e non si risponde (serve accedere)
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.attiva").value(true))
                .andExpect(jsonPath("$.vanno").value(0)).andExpect(jsonPath("$.partecipanti").doesNotExist());
        mvc.perform(put(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(risposta("SI")))
                .andExpect(status().isUnauthorized());

        mvc.perform(put(url).with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(risposta("SI"))).andExpect(status().isNoContent());
        mvc.perform(put(url).with(user(String.valueOf(luca.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(risposta("FORSE"))).andExpect(status().isNoContent());
        // Cambiare idea sostituisce la risposta, non ne aggiunge un'altra
        mvc.perform(put(url).with(user(String.valueOf(luca.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(risposta("NO"))).andExpect(status().isNoContent());
        mvc.perform(put(url).with(user(String.valueOf(luca.getId())).roles("UTENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(risposta("BOH"))).andExpect(status().isBadRequest());

        mvc.perform(get(url).with(user(String.valueOf(anna.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.vanno").value(1)).andExpect(jsonPath("$.non").value(1))
                .andExpect(jsonPath("$.mia").value("SI")).andExpect(jsonPath("$.partecipanti").doesNotExist());
        // Chi organizza vede anche chi viene
        mvc.perform(get(url).with(user(String.valueOf(organizza.getId())).roles("UTENTE")))
                .andExpect(jsonPath("$.partecipanti.length()").value(1))
                .andExpect(jsonPath("$.partecipanti[0].username").value("anna.p"));

        mvc.perform(delete(url).with(user(String.valueOf(anna.getId())).roles("UTENTE")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get(url)).andExpect(jsonPath("$.vanno").value(0));
    }

    @Test
    void nonSiRispondeSeNonAttivoOSeFinito() throws Exception {
        Account organizza = account("organizza.q");
        Account anna = account("anna.q");
        long senza = evento(organizza.getId(), false, "now() + interval '2 days'");
        long finito = evento(organizza.getId(), true, "now() - interval '2 days'");
        for (long id : new long[] {senza, finito}) {
            mvc.perform(put("/api/eventi/" + id + "/partecipazione").with(user(String.valueOf(anna.getId())).roles("UTENTE"))
                    .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(risposta("SI"))).andExpect(status().isConflict());
        }
        mvc.perform(get("/api/eventi/999999/partecipazione")).andExpect(status().isNotFound());
        // Un evento nascosto non si vede né si risponde
        jdbc.update("update evento set visibile = false, chiedi_partecipazione = true where id = ?", senza);
        mvc.perform(get("/api/eventi/" + senza + "/partecipazione")).andExpect(status().isNotFound());
    }

    @Test
    void senzaEmailConfermataNonSiRispondeMaSiRitira() throws Exception {
        long id = evento(account("organizza.pc").getId(), true, "now() + interval '2 days'");
        Account nuovo = account("nuovo.pc");
        nuovo.setEmailVerificata(false);
        accountRepository.saveAndFlush(nuovo);
        var lui = user(String.valueOf(nuovo.getId())).roles("UTENTE");
        String url = "/api/eventi/" + id + "/partecipazione";
        for (String scelta : new String[] {"SI", "FORSE", "NO"}) {
            mvc.perform(put(url).with(lui).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(risposta(scelta)))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.codice").value("EMAIL_NON_VERIFICATA"));
        }
        // Chi aveva risposto quando si poteva la può sempre togliere
        jdbc.update("insert into partecipazione (account_id, evento_id, risposta) values (?, ?, 'SI')", nuovo.getId(), id);
        mvc.perform(delete(url).with(lui).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(url)).andExpect(jsonPath("$.vanno").value(0));
    }
}
