package com.funder.backend.account;

import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.account.dto.RegistrazioneRequest;
import com.funder.backend.account.dto.UsernameDisponibileResponse;
import com.funder.backend.comune.ErroreApplicazione;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lo "chef" degli account: qui stanno tutte le regole dell'analisi sulla registrazione.
 */
@Service
@RequiredArgsConstructor
public class AccountService {

    /** Età minima per iscriversi da soli in Italia (GDPR). */
    static final int ETA_MINIMA = 14;

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock orologio;

    @Transactional
    public MioAccountResponse registra(RegistrazioneRequest richiesta) {
        String email = richiesta.email().strip().toLowerCase(Locale.ROOT);
        String username = RegoleUsername.normalizza(richiesta.username());

        controllaUsername(username);
        controllaEta(richiesta.dataNascita());

        if (accountRepository.existsByEmail(email)) {
            throw ErroreApplicazione.conflitto("EMAIL_GIA_REGISTRATA",
                    "Esiste già un account con questa email", "email");
        }
        if (accountRepository.existsByUsername(username)) {
            throw usernamePreso();
        }

        Account account = Account.nuovo(email, passwordEncoder.encode(richiesta.password()),
                username, richiesta.dataNascita());
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            // Due persone hanno scelto la stessa email o lo stesso username nello stesso istante
            throw ErroreApplicazione.conflitto("ACCOUNT_GIA_ESISTENTE",
                    "Email o username già in uso, riprova", null);
        }
        return MioAccountResponse.da(account);
    }

    @Transactional(readOnly = true)
    public UsernameDisponibileResponse usernameDisponibile(String usernameScritto) {
        String username = RegoleUsername.normalizza(usernameScritto);
        try {
            controllaUsername(username);
        } catch (ErroreApplicazione e) {
            return new UsernameDisponibileResponse(false, e.getMessage());
        }
        if (accountRepository.existsByUsername(username)) {
            return new UsernameDisponibileResponse(false, usernamePreso().getMessage());
        }
        return new UsernameDisponibileResponse(true, null);
    }

    private void controllaUsername(String username) {
        if (!RegoleUsername.formatoValido(username)) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_NON_VALIDO",
                    "Lo username deve avere da 3 a 30 caratteri: lettere, numeri, punto e trattino basso",
                    "username");
        }
        if (RegoleUsername.riservato(username)) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_RISERVATO",
                    "Questo username non si può usare", "username");
        }
    }

    private void controllaEta(LocalDate dataNascita) {
        LocalDate oggi = LocalDate.now(orologio);
        if (dataNascita.isAfter(oggi) || dataNascita.isBefore(oggi.minusYears(120))) {
            throw ErroreApplicazione.datiNonValidi("DATA_NASCITA_NON_VALIDA",
                    "La data di nascita non è valida", "dataNascita");
        }
        if (dataNascita.plusYears(ETA_MINIMA).isAfter(oggi)) {
            throw ErroreApplicazione.datiNonValidi("ETA_MINIMA",
                    "Per iscriverti a FUNder devi avere almeno " + ETA_MINIMA + " anni", "dataNascita");
        }
    }

    private static ErroreApplicazione usernamePreso() {
        return ErroreApplicazione.conflitto("USERNAME_PRESO", "Questo username è già preso", "username");
    }
}
