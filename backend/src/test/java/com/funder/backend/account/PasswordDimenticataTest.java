package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Prova "password dimenticata": richiesta → email con link → nuova password → vecchie sessioni chiuse.
 *
 * <p>Niente @Transactional (le email partono solo dopo il salvataggio vero): account e sessioni
 * di prova si cancellano a mano.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class PasswordDimenticataTest {

    private static final String EMAIL = "dimenticata@funder.test";
    private static final String VECCHIA = "vecchia-password-1";
    private static final String NUOVA = "nuova-password-2";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    /** Un postino finto: registra le email invece di spedirle. */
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
                EMAIL, passwordEncoder.encode(VECCHIA), "dimenticata.test", LocalDate.of(1990, 1, 1)));
    }

    private ResultActions json(String indirizzo, String corpo) throws Exception {
        return mvc.perform(post(indirizzo).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions login(String password) throws Exception {
        return json("/api/auth/login", "{\"identificativo\": \"%s\", \"password\": \"%s\"}".formatted(EMAIL, password));
    }

    private String tokenDallEmail() {
        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(3000)).send(email.capture());
        assertThat(email.getValue().getTo()).containsExactly(EMAIL);
        Matcher link = Pattern.compile("/reimposta-password\\?token=([A-Za-z0-9_-]+)")
                .matcher(email.getValue().getText());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    private ResultActions reimposta(String token, String nuovaPassword) throws Exception {
        return json("/api/auth/reimposta-password",
                "{\"token\": \"%s\", \"nuovaPassword\": \"%s\"}".formatted(token, nuovaPassword));
    }

    @Test
    void giroCompleto() throws Exception {
        // Una sessione aperta con la vecchia password (per esempio su un altro dispositivo)
        MvcResult accesso = login(VECCHIA).andExpect(status().isOk()).andReturn();
        Cookie vecchiaSessione = accesso.getResponse().getCookie("SESSION");
        mvc.perform(get("/api/me").cookie(vecchiaSessione)).andExpect(status().isOk());

        // Richiesta del link
        json("/api/auth/password-dimenticata", "{\"email\": \"  Dimenticata@Funder.TEST \"}")
                .andExpect(status().isAccepted());
        String token = tokenDallEmail();

        // Nuova password
        reimposta(token, NUOVA).andExpect(status().isNoContent());

        login(VECCHIA).andExpect(status().isUnauthorized());
        login(NUOVA).andExpect(status().isOk());
        // La sessione aperta prima del cambio password è stata chiusa
        mvc.perform(get("/api/me").cookie(vecchiaSessione)).andExpect(status().isUnauthorized());

        // Il link è usa e getta
        reimposta(token, "altra-password-3")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
    }

    @Test
    void passwordTroppoDebolePerdonaIlLink() throws Exception {
        json("/api/auth/password-dimenticata", "{\"email\": \"%s\"}".formatted(EMAIL)).andExpect(status().isAccepted());
        String token = tokenDallEmail();

        reimposta(token, "corta").andExpect(status().isBadRequest());
        reimposta(token, "😀".repeat(30))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("PASSWORD_TROPPO_LUNGA"));

        // Il link non si è bruciato: con una password buona funziona
        reimposta(token, NUOVA).andExpect(status().isNoContent());
    }

    @Test
    void emailSconosciutaDaLaStessaRispostaENonMandaEmail() throws Exception {
        String rispostaVera = json("/api/auth/password-dimenticata", "{\"email\": \"%s\"}".formatted(EMAIL))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String rispostaFinta = json("/api/auth/password-dimenticata", "{\"email\": \"nessuno@funder.test\"}")
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();

        assertThat(rispostaFinta).isEqualTo(rispostaVera);
        tokenDallEmail(); // arriva UNA sola email: quella dell'account vero
    }

    @Test
    void unAccountSospesoNonRiceveIlLink() throws Exception {
        account.setSospeso(true);
        accountRepository.saveAndFlush(account);

        json("/api/auth/password-dimenticata", "{\"email\": \"%s\"}".formatted(EMAIL)).andExpect(status().isAccepted());

        verify(mailSender, after(1000).never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void unLinkInventatoNonVale() throws Exception {
        reimposta("codice-inventato", NUOVA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
    }
}
