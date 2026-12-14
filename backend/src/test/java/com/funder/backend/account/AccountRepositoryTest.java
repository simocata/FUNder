package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Prova che un account si salva e si rilegge correttamente dal database vero
 * (quello di docker-compose). Ogni test viene annullato alla fine: non resta niente.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AccountRepositoryTest {

    @Autowired
    AccountRepository repository;

    @Test
    void salvaERileggeUnAccount() {
        Account nuovo = Account.nuovo("prova@funder.it", "hash-finto", "prova.test", LocalDate.of(2000, 5, 17));
        repository.saveAndFlush(nuovo);

        Account letto = repository.findByUsername("prova.test").orElseThrow();

        assertThat(letto.getId()).isNotNull();
        assertThat(letto.getEmail()).isEqualTo("prova@funder.it");
        assertThat(letto.getDataNascita()).isEqualTo(LocalDate.of(2000, 5, 17));
        assertThat(letto.getRuolo()).isEqualTo(Ruolo.UTENTE);
        assertThat(letto.isEmailVerificata()).isFalse();
        assertThat(letto.isRegistrazioneCompletata()).isTrue();
        assertThat(repository.existsByEmail("prova@funder.it")).isTrue();
        assertThat(repository.existsByEmail("nessuno@funder.it")).isFalse();
    }
}
