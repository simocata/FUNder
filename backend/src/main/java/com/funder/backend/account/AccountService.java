package com.funder.backend.account;

import com.funder.backend.account.dto.CambiaEmailRequest;
import com.funder.backend.account.dto.CambiaPasswordRequest;
import com.funder.backend.account.dto.CompletaRegistrazioneRequest;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.account.dto.RegistrazioneRequest;
import com.funder.backend.account.dto.ReimpostaPasswordRequest;
import com.funder.backend.account.dto.UsernameDisponibileResponse;
import com.funder.backend.account.dto.VerificaEmailRequest;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.email.EmailDaInviare;
import com.funder.backend.sicurezza.GestoreSessione;
import com.funder.backend.sicurezza.Limitatore;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Lo "chef" degli account: qui stanno tutte le regole dell'analisi sulla registrazione.
 */
@Service
@RequiredArgsConstructor
public class AccountService {

    /** Età minima per iscriversi da soli in Italia (GDPR). */
    static final int ETA_MINIMA = 14;

    /** Tempo minimo tra due email di verifica richieste dalla stessa persona. */
    static final Duration PAUSA_TRA_DUE_INVII = Duration.ofMinutes(1);

    /** Limite di BCrypt, in byte. */
    static final int PASSWORD_MAX_BYTE = 72;

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock orologio;
    private final TokenEmailService tokenEmailService;
    private final ApplicationEventPublisher eventi;
    private final GestoreSessione gestoreSessione;
    private final UsernameService usernameService;
    private final Limitatore limitatore;

    @Value("${funder.sito.indirizzo}")
    private String indirizzoSito;

    /**
     * Una password finta da confrontare quando l'account non esiste: così il tempo di risposta
     * è lo stesso e nessuno può scoprire chi è iscritto misurando quanto ci mette il login.
     */
    private String hashFinto;

    @PostConstruct
    void preparaHashFinto() {
        hashFinto = passwordEncoder.encode("password-finta-per-il-tempo-di-risposta");
    }

    /** Il login: email OPPURE username, più la password. Messaggio sempre generico se qualcosa non torna. */
    @Transactional(readOnly = true)
    public Account autentica(String identificativo, String password) {
        String chi = identificativo.strip();
        Optional<Account> trovato = chi.contains("@")
                ? accountRepository.findByEmail(chi.toLowerCase(Locale.ROOT))
                : accountRepository.findByUsername(RegoleUsername.normalizza(chi));

        String hash = trovato.map(Account::getPasswordHash).orElse(hashFinto);
        // BCrypt legge al massimo 72 byte: una password più lunga non può essere quella giusta
        boolean passwordCorretta = password.getBytes(StandardCharsets.UTF_8).length <= PASSWORD_MAX_BYTE
                && passwordEncoder.matches(password, hash);

        // Chi entra solo con Google non ha una password: il login classico non gli è permesso,
        // qualunque cosa si scriva (anche la password finta usata per i tempi di risposta)
        boolean haPassword = trovato.map(a -> a.getPasswordHash() != null).orElse(false);

        if (!haPassword || !passwordCorretta) {
            throw ErroreApplicazione.nonAutenticato("CREDENZIALI_NON_VALIDE",
                    "Email, username o password non corretti");
        }
        Account account = trovato.get();
        if (account.isSospeso()) {
            throw ErroreApplicazione.vietato("ACCOUNT_SOSPESO", "Il tuo account è stato sospeso");
        }
        return account;
    }

    /** I dati dell'account loggato; vuoto se nel frattempo è stato cancellato o sospeso. */
    @Transactional(readOnly = true)
    public Optional<MioAccountResponse> mioAccount(long id) {
        return accountRepository.findById(id)
                .filter(account -> !account.isSospeso())
                .map(MioAccountResponse::da);
    }

    /** Chi è entrato con Google sceglie lo username e dice la data di nascita: solo la prima volta. */
    @Transactional
    public MioAccountResponse completaRegistrazione(long id, CompletaRegistrazioneRequest richiesta) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA", "Devi accedere per continuare"));
        if (account.isRegistrazioneCompletata()) {
            throw ErroreApplicazione.conflitto("REGISTRAZIONE_GIA_COMPLETATA", "Hai già completato la registrazione", null);
        }
        String username = RegoleUsername.normalizza(richiesta.username());
        controllaUsername(username);
        controllaEta(richiesta.dataNascita());
        if (usernameService.occupato(username, id)) {
            throw usernamePreso();
        }
        account.completaRegistrazione(username, richiesta.dataNascita());
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            throw usernamePreso();
        }
        return MioAccountResponse.da(account);
    }

    @Transactional
    public MioAccountResponse registra(RegistrazioneRequest richiesta) {
        String email = richiesta.email().strip().toLowerCase(Locale.ROOT);
        String username = RegoleUsername.normalizza(richiesta.username());

        controllaUsername(username);
        controllaPassword(richiesta.password(), username, email);
        controllaEta(richiesta.dataNascita());

        if (accountRepository.existsByEmail(email)) {
            throw ErroreApplicazione.conflitto("EMAIL_GIA_REGISTRATA",
                    "Esiste già un account con questa email", "email");
        }
        if (usernameService.occupato(username, null)) {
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
        mandaEmailDiVerifica(account);
        return MioAccountResponse.da(account);
    }

    /** Il clic sul link dell'email di conferma. */
    @Transactional(noRollbackFor = ErroreApplicazione.class)
    public void verificaEmail(VerificaEmailRequest richiesta) {
        Account account = tokenEmailService.usa(richiesta.token(), TipoToken.VERIFICA);
        account.setEmailVerificata(true);
    }

    /** "Non mi è arrivata l'email di conferma": ne manda una nuova (al massimo una al minuto). */
    @Transactional
    public void reinviaVerifica(long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA",
                        "Devi accedere per continuare"));
        if (account.isEmailVerificata()) {
            throw ErroreApplicazione.conflitto("EMAIL_GIA_VERIFICATA", "La tua email è già stata confermata", null);
        }
        tokenEmailService.ultimoInvio(account, TipoToken.VERIFICA).ifPresent(ultimo -> {
            if (ultimo.plus(PAUSA_TRA_DUE_INVII).isAfter(orologio.instant())) {
                throw ErroreApplicazione.troppeRichieste("TROPPO_PRESTO",
                        "Ti abbiamo appena scritto: aspetta un minuto e riprova");
            }
        });
        mandaEmailDiVerifica(account);
    }

    /**
     * "Password dimenticata". Non dice MAI se l'email è iscritta o no (la risposta è sempre la stessa):
     * così nessuno può scoprire chi ha un account. Gli account sospesi non ricevono il link, e a un'email mai confermata
     * (potrebbe essere di un estraneo) si scrive solo entro il limite del giorno.
     */
    @Transactional
    public void passwordDimenticata(String emailScritta) {
        String email = emailScritta.strip().toLowerCase(Locale.ROOT);
        accountRepository.findByEmail(email)
                .filter(account -> !account.isSospeso())
                .filter(account -> account.isEmailVerificata() || siPuòAncoraScrivereA(account.getEmail()))
                .ifPresent(this::mandaEmailDiReset);
    }

    /** Il clic sul link dell'email "password dimenticata", con la nuova password scelta. */
    @Transactional(noRollbackFor = ErroreApplicazione.class)
    public void reimpostaPassword(ReimpostaPasswordRequest richiesta) {
        // Prima la password, poi il link: se la password non va bene, il link non si "brucia"
        controllaPassword(richiesta.nuovaPassword(), null, null);
        Account account = tokenEmailService.usa(richiesta.token(), TipoToken.RESET_PASSWORD);
        account.setPasswordHash(passwordEncoder.encode(richiesta.nuovaPassword()));
        // Se chi è entrato di nascosto aveva chiesto di cambiare l'email, quel link non deve più valere
        tokenEmailService.annulla(account, TipoToken.CAMBIO_EMAIL);
        // Chi aveva rubato la vecchia password non deve restare dentro: tutte le sessioni vengono chiuse,
        // ma SOLO dopo che il database ha salvato la nuova password (se il salvataggio fallisse,
        // nessuno verrebbe disconnesso per niente)
        long accountId = account.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                gestoreSessione.chiudiTutte(accountId);
            }
        });
    }

    /**
     * «Cambia password» dalle impostazioni: serve la password di adesso (una sessione lasciata aperta non basta).
     * Le altre sessioni le chiude il controller, dopo il salvataggio.
     */
    @Transactional
    public void cambiaPassword(long accountId, CambiaPasswordRequest richiesta) {
        Account account = conPassword(accountId, richiesta.passwordAttuale());
        controllaPassword(richiesta.nuovaPassword(), account.getUsername(), account.getEmail());
        if (passwordEncoder.matches(richiesta.nuovaPassword(), account.getPasswordHash())) {
            throw ErroreApplicazione.datiNonValidi("PASSWORD_UGUALE", "È la password che usi già: scegline un'altra", "password");
        }
        account.setPasswordHash(passwordEncoder.encode(richiesta.nuovaPassword()));
        tokenEmailService.annulla(account, TipoToken.RESET_PASSWORD, TipoToken.CAMBIO_EMAIL);
        if (account.isEmailVerificata()) {
            eventi.publishEvent(new EmailDaInviare(account.getEmail(), "La tua password su FUNder è cambiata", """
                    Ciao @%s,

                    la password del tuo account FUNder è stata appena cambiata, e gli altri dispositivi sono stati disconnessi.

                    Se non sei stato tu, scegline subito una nuova da qui:
                    %s/password-dimenticata
                    """.formatted(nome(account), indirizzoSito)));
        }
    }

    /** «Cambia email»: il link va al NUOVO indirizzo. Finché non viene aperto non cambia niente. */
    @Transactional
    public void chiediCambioEmail(long accountId, CambiaEmailRequest richiesta) {
        Account account = conPassword(accountId, richiesta.passwordAttuale());
        String nuova = richiesta.nuovaEmail().strip().toLowerCase(Locale.ROOT);
        if (nuova.equals(account.getEmail())) {
            throw ErroreApplicazione.datiNonValidi("EMAIL_UGUALE", "È già l'email del tuo account", "nuovaEmail");
        }
        if (accountRepository.existsByEmail(nuova)) {
            throw emailPresa();
        }
        contaEmailVerso(nuova);
        String link = indirizzoSito + "/verifica-email?cambio=1&token=" + tokenEmailService.crea(account, TipoToken.CAMBIO_EMAIL, nuova);
        eventi.publishEvent(new EmailDaInviare(nuova, "Conferma la tua nuova email su FUNder", """
                Ciao @%s,

                hai chiesto di usare questo indirizzo per il tuo account FUNder. Per confermare apri questo link:

                %s

                Il link vale 1 ora. Se non sei stato tu, ignora questa email: non cambia niente.
                """.formatted(nome(account), link)));
    }

    /** Il clic sul link arrivato al nuovo indirizzo: da ora l'email dell'account è quella. */
    @Transactional(noRollbackFor = ErroreApplicazione.class)
    public void confermaCambioEmail(VerificaEmailRequest richiesta) {
        TokenEmail link = tokenEmailService.consuma(richiesta.token(), TipoToken.CAMBIO_EMAIL);
        Account account = link.getAccount();
        if (accountRepository.existsByEmail(link.getNuovaEmail())) {
            throw emailPresa(); // qualcuno si è iscritto con quell'indirizzo mentre il link aspettava
        }
        String vecchia = account.getEmail();
        boolean vecchiaConfermata = account.isEmailVerificata();
        account.setEmail(link.getNuovaEmail());
        account.setEmailVerificata(true);
        // I link mandati al vecchio indirizzo (conferma, nuova password) non devono più funzionare
        tokenEmailService.annulla(account, TipoToken.VERIFICA, TipoToken.RESET_PASSWORD);
        accountRepository.saveAndFlush(account);
        if (vecchiaConfermata) { // un indirizzo mai confermato può essere di un'altra persona: non le si scrive
            eventi.publishEvent(new EmailDaInviare(vecchia, "L'email del tuo account FUNder è cambiata", """
                    Ciao @%s,

                    da ora il tuo account FUNder usa un altro indirizzo email, e qui non ti scriveremo più.

                    Se non sei stato tu, scrivici subito: %s/assistenza
                    """.formatted(nome(account), indirizzoSito)));
        }
    }

    /** L'account, dopo aver controllato la sua password. */
    private Account conPassword(long accountId, String password) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA", "Devi accedere per continuare"));
        if (account.getPasswordHash() == null) {
            throw ErroreApplicazione.conflitto("SENZA_PASSWORD",
                    "Entri con Google e non hai ancora una password: scegline prima una", null);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTE
                || !passwordEncoder.matches(password, account.getPasswordHash())) {
            throw ErroreApplicazione.datiNonValidi("PASSWORD_ERRATA", "La password non è corretta", "passwordAttuale");
        }
        return account;
    }

    private static String nome(Account account) {
        return account.getUsername() != null ? account.getUsername() : "";
    }

    private static ErroreApplicazione emailPresa() {
        return ErroreApplicazione.conflitto("EMAIL_GIA_REGISTRATA", "Esiste già un account con questa email", "nuovaEmail");
    }

    private void mandaEmailDiReset(Account account) {
        String codice = tokenEmailService.crea(account, TipoToken.RESET_PASSWORD);
        String link = indirizzoSito + "/reimposta-password?token=" + codice;
        eventi.publishEvent(new EmailDaInviare(account.getEmail(), "Nuova password per FUNder", """
                Ciao @%s,

                hai chiesto di scegliere una nuova password per FUNder. Apri questo link:

                %s

                Il link vale 1 ora e si può usare una volta sola.
                Se non sei stato tu, ignora questa email: la tua password non cambia.
                """.formatted(account.getUsername() != null ? account.getUsername() : "", link)));
    }

    /**
     * Un indirizzo non ancora confermato può essere di un estraneo: gli si scrive poche volte al giorno, da qualunque
     * account arrivi la richiesta. Conta la casella vera: «anna+1@…» arriva ad «anna@…», e Gmail non guarda i punti.
     */
    private void contaEmailVerso(String indirizzo) {
        String casella = indirizzo.replaceFirst("\\+[^@]*@", "@");
        int chiocciola = casella.indexOf('@');
        if (casella.endsWith("@gmail.com") || casella.endsWith("@googlemail.com")) {
            casella = casella.substring(0, chiocciola).replace(".", "") + "@gmail.com";
        }
        limitatore.consuma(Limitatore.Regola.EMAIL_STESSA_CASELLA, casella);
    }

    /** Come sopra, ma senza dare errore a chi sta chiedendo. */
    private boolean siPuòAncoraScrivereA(String indirizzo) {
        try {
            contaEmailVerso(indirizzo);
            return true;
        } catch (ErroreApplicazione troppe) {
            return false;
        }
    }

    private void mandaEmailDiVerifica(Account account) {
        contaEmailVerso(account.getEmail());
        String codice = tokenEmailService.crea(account, TipoToken.VERIFICA);
        String link = indirizzoSito + "/verifica-email?token=" + codice;
        eventi.publishEvent(new EmailDaInviare(account.getEmail(), "Conferma la tua email su FUNder", """
                Ciao @%s,

                benvenuto su FUNder! Per confermare la tua email apri questo link:

                %s

                Il link vale 24 ore. Se non ti sei registrato tu, ignora questa email.
                """.formatted(account.getUsername(), link)));
    }

    @Transactional(readOnly = true)
    public UsernameDisponibileResponse usernameDisponibile(String usernameScritto) {
        String username = RegoleUsername.normalizza(usernameScritto);
        try {
            controllaUsername(username);
        } catch (ErroreApplicazione e) {
            return new UsernameDisponibileResponse(false, e.getMessage());
        }
        if (usernameService.occupato(username, null)) {
            return new UsernameDisponibileResponse(false, usernamePreso().getMessage());
        }
        return new UsernameDisponibileResponse(true, null);
    }

    private void controllaUsername(String username) {
        RegoleUsername.controlla(username, false);
    }

    /** BCrypt legge al massimo 72 BYTE (non caratteri): una emoji ne pesa 4, una lettera accentata 2. */
    private void controllaPassword(String password, String username, String email) {
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTE) {
            throw ErroreApplicazione.datiNonValidi("PASSWORD_TROPPO_LUNGA",
                    "La password è troppo lunga (con emoji e lettere accentate il limite si raggiunge prima)",
                    "password");
        }
        if (PasswordFacili.facile(password, username, email)) {
            throw ErroreApplicazione.datiNonValidi("PASSWORD_TROPPO_FACILE",
                    "Questa password è facile da indovinare: scegline un'altra, per esempio tre parole a caso", "password");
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
