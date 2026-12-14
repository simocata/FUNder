package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.funder.backend.PuliziaSessioni;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Prova il giro completo: registrazione → email con il link → clic sul link → email verificata.
 *
 * <p>Qui NON usiamo @Transactional: l'email parte solo dopo che il database ha salvato davvero.
 * Per questo alla fine cancelliamo a mano l'account di prova.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(PuliziaSessioni.class)
class VerificaEmailTest {

    private static final String EMAIL = "verifica@funder.test";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accountRepository;

    /** Un "postino finto": registra le email invece di spedirle. */
    @MockitoBean
    JavaMailSender mailSender;

    @AfterEach
    void pulisci() {
        accountRepository.findByEmail(EMAIL).ifPresent(accountRepository::delete);
    }

    @Test
    void ilLinkDellEmailVerificaLAccountEPoiNonVaPiu() throws Exception {
        mvc.perform(post("/api/auth/registrazione").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "password123", "username": "verifica.test",
                                 "dataNascita": "2000-01-01", "accettoTermini": true}
                                """.formatted(EMAIL)))
                .andExpect(status().isCreated());

        // L'email è partita, verso la persona giusta, con il link dentro
        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(3000)).send(email.capture());
        assertThat(email.getValue().getTo()).containsExactly(EMAIL);
        Matcher link = Pattern.compile("/verifica-email\\?token=([A-Za-z0-9_-]+)").matcher(email.getValue().getText());
        assertThat(link.find()).isTrue();
        String token = link.group(1);

        assertThat(accountRepository.findByEmail(EMAIL).orElseThrow().isEmailVerificata()).isFalse();

        // Clic sul link
        verifica(token).andExpect(status().isNoContent());
        assertThat(accountRepository.findByEmail(EMAIL).orElseThrow().isEmailVerificata()).isTrue();

        // Usa e getta: la seconda volta non vale più
        verifica(token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
    }

    @Test
    void unLinkInventatoNonVale() throws Exception {
        verifica("codice-inventato")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codice").value("LINK_NON_VALIDO"));
    }

    private org.springframework.test.web.servlet.ResultActions verifica(String token) throws Exception {
        return mvc.perform(post("/api/auth/verifica-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + token + "\"}"));
    }
}
