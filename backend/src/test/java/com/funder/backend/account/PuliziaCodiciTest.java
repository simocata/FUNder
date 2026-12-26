package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.funder.backend.PuliziaSessioni;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** I codici dei link email scaduti si cancellano; quelli validi restano. */
@SpringBootTest
@ExtendWith(PuliziaSessioni.class)
@Transactional
class PuliziaCodiciTest {

    @Autowired TokenEmailService servizio;
    @Autowired TokenEmailRepository codici;
    @Autowired AccountRepository accountRepository;

    @Test
    void siCancellanoSoloQuelliScaduti() {
        Account account = accountRepository.saveAndFlush(
                Account.nuovo("codici@funder.test", "hash", "codici.test", LocalDate.of(1990, 1, 1)));
        Instant adesso = Instant.now();
        TokenEmail scaduto = codici.saveAndFlush(
                new TokenEmail(account, "a".repeat(64), TipoToken.RESET_PASSWORD, null, adesso.minus(Duration.ofDays(3))));
        TokenEmail valido = codici.saveAndFlush(new TokenEmail(account, "b".repeat(64), TipoToken.VERIFICA, null, adesso));

        servizio.cancellaScaduti();

        assertThat(codici.findByHashTokenAndTipo(scaduto.getHashToken(), TipoToken.RESET_PASSWORD)).isEmpty();
        assertThat(codici.findByHashTokenAndTipo(valido.getHashToken(), TipoToken.VERIFICA)).isPresent();
    }
}
