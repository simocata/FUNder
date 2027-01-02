package com.funder.backend.google;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.account.RegoleUsername;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.comune.Testi;
import com.funder.backend.sicurezza.GestoreSessione;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** "Continua con Google": trova, collega o crea l'account. La sessione la avvia il controller. */
@Service
@RequiredArgsConstructor
public class GoogleService {

    private final VerificatoreGoogle verificatore;
    private final AccountRepository accountRepository;
    private final JdbcClient jdbc;
    private final GestoreSessione gestoreSessione;

    @Transactional
    public Account accedi(String credenziale) {
        IdentitaGoogle google = verificatore.verifica(credenziale);
        if (!google.emailVerificata()) {
            throw ErroreApplicazione.nonAutenticato("GOOGLE_EMAIL_NON_VERIFICATA", "L'email del tuo account Google non è verificata");
        }

        Account account = jdbc.sql("SELECT account_id FROM accesso_esterno WHERE fornitore = 'GOOGLE' AND codice_esterno = ?")
                .param(google.codice()).query(Long.class).optional()
                .flatMap(accountRepository::findById)
                .orElseGet(() -> collegaOCrea(google));

        if (account.isSospeso()) {
            throw ErroreApplicazione.vietato("ACCOUNT_SOSPESO", "Il tuo account è stato sospeso");
        }
        return account;
    }

    private Account collegaOCrea(IdentitaGoogle google) {
        Account account = accountRepository.findByEmail(google.email()).orElse(null);
        if (account != null) {
            if (!account.isEmailVerificata()) {
                // Qualcuno si era iscritto con questa email senza confermarla (forse non era sua).
                // Google ora prova che l'email è di chi sta entrando: la password messa da quell'altra
                // persona non deve più funzionare, e le sue sessioni si chiudono.
                account.setEmailVerificata(true);
                account.setPasswordHash(null);
                long id = account.getId();
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        gestoreSessione.chiudiTutte(id);
                    }
                });
            }
        } else {
            account = Account.daGoogle(google.email(), nome(google.nome()));
        }
        try {
            account = accountRepository.saveAndFlush(account);
            jdbc.sql("INSERT INTO accesso_esterno (account_id, fornitore, codice_esterno) VALUES (?, 'GOOGLE', ?)")
                    .params(account.getId(), google.codice()).update();
        } catch (DataIntegrityViolationException e) {
            // Due richieste insieme per la stessa persona: basta riprovare
            throw ErroreApplicazione.conflitto("RIPROVA", "Qualcosa è andato storto, riprova", null);
        }
        return account;
    }

    /** Il nome dell'account Google, con le stesse regole di chi lo scrive nelle Impostazioni: se non va bene resta vuoto. */
    private static String nome(String daGoogle) {
        String nome = daGoogle == null ? "" : Testi.suUnaRiga(Testi.pulisci(daGoogle));
        return nome.isEmpty() || RegoleUsername.sembraChiGestisce(nome) ? null
                : nome.substring(0, Math.min(nome.length(), 100));
    }
}
