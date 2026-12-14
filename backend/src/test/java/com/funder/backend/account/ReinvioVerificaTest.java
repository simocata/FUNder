package com.funder.backend.account;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

/** "Rimandami l'email di conferma": solo per chi è loggato e non ha ancora confermato, al massimo una al minuto. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class ReinvioVerificaTest {

    private static final String EMAIL = "reinvio@funder.test";
    private static final String PASSWORD = "password-giusta-123";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    JavaMailSender mailSender;

    Account account;

    @AfterEach
    void pulisci() {
        accountRepository.findByEmail(EMAIL).ifPresent(a -> {
            jdbc.update("delete from spring_session where principal_name = ?", String.valueOf(a.getId()));
            accountRepository.delete(a);
        });
    }

    @BeforeEach
    void creaAccount() {
        pulisci();
        account = accountRepository.saveAndFlush(Account.nuovo(
                EMAIL, passwordEncoder.encode(PASSWORD), "reinvio.test", LocalDate.of(1990, 1, 1)));
    }

    private Cookie accedi() throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificativo\": \"%s\", \"password\": \"%s\"}".formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    @Test
    void senzaLoginNonSiPuoChiedere() throws Exception {
        mvc.perform(post("/api/me/reinvia-verifica").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void primaVoltaOkSecondaSubitoDopoTroppoPresto() throws Exception {
        Cookie cookie = accedi();

        mvc.perform(post("/api/me/reinvia-verifica").with(csrf()).cookie(cookie)).andExpect(status().isNoContent());
        ArgumentCaptorHelper.ricevutaUnaEmail(mailSender, EMAIL);

        mvc.perform(post("/api/me/reinvia-verifica").with(csrf()).cookie(cookie))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codice").value("TROPPO_PRESTO"));
        verify(mailSender, after(500).times(1)).send(any(SimpleMailMessage.class)); // ancora UNA sola email
    }

    @Test
    void chiHaGiaConfermatoNonPuoRichiederla() throws Exception {
        account.setEmailVerificata(true);
        accountRepository.saveAndFlush(account);
        Cookie cookie = accedi();

        mvc.perform(post("/api/me/reinvia-verifica").with(csrf()).cookie(cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codice").value("EMAIL_GIA_VERIFICATA"));
    }

    /** Piccolo aiuto: controlla che sia partita una email verso l'indirizzo giusto. */
    private static final class ArgumentCaptorHelper {
        static void ricevutaUnaEmail(JavaMailSender mailSender, String destinatario) {
            org.mockito.ArgumentCaptor<SimpleMailMessage> email = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
            verify(mailSender, timeout(3000)).send(email.capture());
            org.assertj.core.api.Assertions.assertThat(email.getValue().getTo()).containsExactly(destinatario);
            org.assertj.core.api.Assertions.assertThat(email.getValue().getText()).contains("/verifica-email?token=");
        }
    }
}
