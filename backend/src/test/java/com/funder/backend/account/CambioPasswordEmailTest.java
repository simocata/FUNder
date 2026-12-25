package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * «Cambia password» e «Cambia email» dalle impostazioni.
 *
 * <p>Niente @Transactional (le email partono solo dopo il salvataggio vero, e le sessioni sono vere):
 * gli account di prova si cancellano a mano.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class CambioPasswordEmailTest {

    private static final String EMAIL = "impostazioni@funder.test";
    private static final String NUOVA_EMAIL = "impostazioni.nuova@funder.test";
    private static final String VECCHIA = "vecchia-password-1";
    private static final String NUOVA = "nuova-password-2";

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;

    /** Un postino finto: registra le email invece di spedirle. */
    @MockitoBean JavaMailSender mailSender;

    Account account;

    @AfterEach
    void pulisci() {
        for (String email : List.of(EMAIL, NUOVA_EMAIL)) {
            accountRepository.findByEmail(email).ifPresent(a -> {
                jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
                accountRepository.delete(a);
            });
        }
    }

    @BeforeEach
    void creaAccount() {
        pulisci();
        account = Account.nuovo(EMAIL, passwordEncoder.encode(VECCHIA), "impostazioni.test", LocalDate.of(1990, 1, 1));
        account.setEmailVerificata(true);
        account = accountRepository.saveAndFlush(account);
    }

    private ResultActions login(String chi, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificativo\": \"%s\", \"password\": \"%s\"}".formatted(chi, password)));
    }

    private Cookie entra(String password) throws Exception {
        return login("impostazioni.test", password).andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    private ResultActions cambiaPassword(Cookie sessione, String attuale, String nuova) throws Exception {
        return mvc.perform(put("/api/me/password").cookie(sessione).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"passwordAttuale\": \"%s\", \"nuovaPassword\": \"%s\"}".formatted(attuale, nuova)));
    }

    private ResultActions cambiaEmail(Cookie sessione, String nuova, String password) throws Exception {
        return mvc.perform(post("/api/me/cambia-email").cookie(sessione).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nuovaEmail\": \"%s\", \"passwordAttuale\": \"%s\"}".formatted(nuova, password)));
    }

    private ResultActions conferma(String token) throws Exception {
        return mvc.perform(post("/api/auth/conferma-cambio-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"%s\"}".formatted(token)));
    }

    /** L'ultima email arrivata a quell'indirizzo. */
    private SimpleMailMessage posta(String destinatario, int quanteInTutto) {
        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(3000).times(quanteInTutto)).send(email.capture());
        return email.getAllValues().stream().filter(m -> List.of(m.getTo()).contains(destinatario)).reduce((a, b) -> b).orElseThrow();
    }

    private static String codice(SimpleMailMessage email) {
        Matcher link = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(email.getText());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    @Test
    void cambiandoPasswordRestaApertaSoloQuestaSessione() throws Exception {
        Cookie altroDispositivo = entra(VECCHIA);
        Cookie questa = entra(VECCHIA);

        cambiaPassword(questa, "sbagliata-del-tutto", NUOVA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PASSWORD_ERRATA")).andExpect(jsonPath("$.campo").value("passwordAttuale"));
        cambiaPassword(questa, VECCHIA, "password123").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PASSWORD_TROPPO_FACILE"));
        cambiaPassword(questa, VECCHIA, VECCHIA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PASSWORD_UGUALE"));

        cambiaPassword(questa, VECCHIA, NUOVA).andExpect(status().isNoContent());

        mvc.perform(get("/api/me").cookie(questa)).andExpect(status().isOk());
        mvc.perform(get("/api/me/account-collegati").cookie(questa)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/me").cookie(altroDispositivo)).andExpect(status().isUnauthorized());
        login(EMAIL, VECCHIA).andExpect(status().isUnauthorized());
        login(EMAIL, NUOVA).andExpect(status().isOk());
        assertThat(posta(EMAIL, 1).getSubject()).contains("password").contains("cambiata");
    }

    @Test
    void lEmailCambiaSoloAprendoIlLinkArrivatoAlNuovoIndirizzo() throws Exception {
        Cookie sessione = entra(VECCHIA);
        cambiaEmail(sessione, NUOVA_EMAIL, "sbagliata-del-tutto").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campo").value("passwordAttuale"));
        cambiaEmail(sessione, EMAIL, VECCHIA).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("EMAIL_UGUALE"));

        cambiaEmail(sessione, " Impostazioni.NUOVA@funder.test", VECCHIA).andExpect(status().isAccepted());
        String codice = codice(posta(NUOVA_EMAIL, 1));
        mvc.perform(get("/api/me").cookie(sessione)).andExpect(jsonPath("$.email").value(EMAIL)); // non ancora

        conferma(codice).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").cookie(sessione)).andExpect(jsonPath("$.email").value(NUOVA_EMAIL))
                .andExpect(jsonPath("$.emailVerificata").value(true));
        login(NUOVA_EMAIL, VECCHIA).andExpect(status().isOk());
        login(EMAIL, VECCHIA).andExpect(status().isUnauthorized());
        assertThat(posta(EMAIL, 2).getSubject()).contains("è cambiata"); // il vecchio indirizzo viene avvisato

        conferma(codice).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
    }

    @Test
    void cambiandoLaPasswordIlLinkDelCambioEmailNonValePiu() throws Exception {
        Cookie sessione = entra(VECCHIA);
        cambiaEmail(sessione, NUOVA_EMAIL, VECCHIA).andExpect(status().isAccepted());
        String codice = codice(posta(NUOVA_EMAIL, 1));
        cambiaPassword(sessione, VECCHIA, NUOVA).andExpect(status().isNoContent());
        conferma(codice).andExpect(status().isBadRequest());
        assertThat(accountRepository.findByEmail(EMAIL)).isPresent();
    }

    @Test
    void unEmailGiaUsataNonSiPuoPrendere() throws Exception {
        Cookie sessione = entra(VECCHIA);
        cambiaEmail(sessione, NUOVA_EMAIL, VECCHIA).andExpect(status().isAccepted());
        String codice = codice(posta(NUOVA_EMAIL, 1));
        accountRepository.saveAndFlush(Account.nuovo(NUOVA_EMAIL, "hash", "impostazioni.altro", LocalDate.of(1990, 1, 1)));

        conferma(codice).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("EMAIL_GIA_REGISTRATA"));
        cambiaEmail(sessione, NUOVA_EMAIL, VECCHIA).andExpect(status().isConflict()).andExpect(jsonPath("$.campo").value("nuovaEmail"));
        assertThat(accountRepository.findByEmail(EMAIL)).isPresent();
    }

    @Test
    void aUnIndirizzoMaiConfermatoNonSiScrive() throws Exception {
        jdbc.update("update account set email_verificata = false where id = ?", account.getId());
        Cookie sessione = entra(VECCHIA);
        cambiaEmail(sessione, NUOVA_EMAIL, VECCHIA).andExpect(status().isAccepted());
        conferma(codice(posta(NUOVA_EMAIL, 1))).andExpect(status().isNoContent());
        verify(mailSender, after(700).times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void serveLAccessoEUnaPassword() throws Exception {
        mvc.perform(put("/api/me/password").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        Cookie sessione = entra(VECCHIA);
        jdbc.update("update account set password_hash = null where id = ?", account.getId()); // entra solo con Google
        cambiaEmail(sessione, NUOVA_EMAIL, VECCHIA).andExpect(status().isConflict()).andExpect(jsonPath("$.codice").value("SENZA_PASSWORD"));
        cambiaPassword(sessione, VECCHIA, NUOVA).andExpect(status().isConflict());
        verify(mailSender, after(300).never()).send(any(SimpleMailMessage.class));
    }
}
