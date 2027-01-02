package com.funder.backend.account;

import com.funder.backend.account.dto.LoginRequest;
import com.funder.backend.account.dto.MessaggioResponse;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.account.dto.PasswordDimenticataRequest;
import com.funder.backend.account.dto.ReimpostaPasswordRequest;
import com.funder.backend.account.dto.RegistrazioneRequest;
import com.funder.backend.account.dto.UsernameDisponibileResponse;
import com.funder.backend.account.dto.VerificaEmailRequest;
import com.funder.backend.sicurezza.GestoreSessione;
import com.funder.backend.sicurezza.IndirizzoDiRete;
import com.funder.backend.sicurezza.Limitatore;
import com.funder.backend.sicurezza.Limitatore.Regola;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Il "cameriere" di registrazione e login: riceve le richieste, controlla il foglietto
 * (@Valid) e passa tutto ad AccountService. Non decide niente.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AccountService accountService;
    private final GestoreSessione gestoreSessione;
    private final AccountCollegatiService accountCollegati;
    private final Limitatore limitatore;

    @PostMapping("/registrazione")
    @ResponseStatus(HttpStatus.CREATED)
    public MioAccountResponse registrazione(@Valid @RequestBody RegistrazioneRequest richiesta,
                                            HttpServletRequest httpRichiesta) {
        String indirizzo = IndirizzoDiRete.di(httpRichiesta);
        limitatore.consuma(Regola.REGISTRAZIONE_TENTATIVI, indirizzo);
        limitatore.consuma(Regola.ACCOUNT_CREATI, indirizzo);
        try {
            return accountService.registra(richiesta);
        } catch (RuntimeException e) {
            limitatore.restituisci(Regola.ACCOUNT_CREATI, indirizzo); // nessun account creato
            throw e;
        }
    }

    @PostMapping("/login")
    public MioAccountResponse login(@Valid @RequestBody LoginRequest richiesta,
                                    HttpServletRequest httpRichiesta, HttpServletResponse httpRisposta) {
        String indirizzo = IndirizzoDiRete.di(httpRichiesta);
        // La chiave tiene insieme indirizzo e account: chi sbaglia apposta non blocca il vero proprietario
        String identificativo = richiesta.identificativo().strip().toLowerCase(Locale.ROOT);
        String chi = indirizzo + " " + identificativo;
        limitatore.consuma(Regola.LOGIN_INDIRIZZO, indirizzo);
        limitatore.consuma(Regola.LOGIN_ACCOUNT, chi);
        // Limite in tutto, da qualunque indirizzo. Non vale da dove l'account è già entrato:
        // altrimenti basterebbe sbagliare apposta per lasciare fuori il vero proprietario
        boolean indirizzoNuovo = !limitatore.ricordato(Regola.INDIRIZZO_NOTO, chi);
        if (indirizzoNuovo) {
            limitatore.consuma(Regola.LOGIN_OVUNQUE, identificativo);
        }
        Account account = accountService.autentica(richiesta.identificativo(), richiesta.password());
        limitatore.restituisci(Regola.LOGIN_INDIRIZZO, indirizzo);
        limitatore.azzera(Regola.LOGIN_ACCOUNT, chi);
        if (indirizzoNuovo) {
            limitatore.restituisci(Regola.LOGIN_OVUNQUE, identificativo);
        }
        limitatore.ricorda(Regola.INDIRIZZO_NOTO, chi);
        accountCollegati.accedi(account, richiesta.aggiungiAccount(), httpRichiesta, httpRisposta);
        return MioAccountResponse.da(account);
    }

    /** Esce da TUTTI gli account collegati in questo browser (per uno solo: /api/me/account-collegati/esci). */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest httpRichiesta, HttpServletResponse httpRisposta) {
        gestoreSessione.chiudi(httpRichiesta, httpRisposta);
    }

    @PostMapping("/verifica-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verificaEmail(@Valid @RequestBody VerificaEmailRequest richiesta) {
        accountService.verificaEmail(richiesta);
    }

    /** Il link di «Cambia email», arrivato al nuovo indirizzo. */
    @PostMapping("/conferma-cambio-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confermaCambioEmail(@Valid @RequestBody VerificaEmailRequest richiesta) {
        accountService.confermaCambioEmail(richiesta);
    }

    @PostMapping("/password-dimenticata")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessaggioResponse passwordDimenticata(@Valid @RequestBody PasswordDimenticataRequest richiesta,
                                                 HttpServletRequest httpRichiesta) {
        // Contano allo stesso modo le email iscritte e no: il limite non rivela niente
        limitatore.consuma(Regola.RECUPERO_INDIRIZZO, IndirizzoDiRete.di(httpRichiesta));
        limitatore.consuma(Regola.RECUPERO_EMAIL, richiesta.email().toLowerCase(Locale.ROOT));
        accountService.passwordDimenticata(richiesta.email());
        // Sempre lo stesso messaggio, che l'email esista o no
        return new MessaggioResponse("Se l'email è iscritta a FUNder, ti abbiamo scritto un link per scegliere una nuova password");
    }

    @PostMapping("/reimposta-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reimpostaPassword(@Valid @RequestBody ReimpostaPasswordRequest richiesta) {
        accountService.reimpostaPassword(richiesta);
    }

    @GetMapping("/username-disponibile")
    public UsernameDisponibileResponse usernameDisponibile(@RequestParam String username,
                                                           HttpServletRequest httpRichiesta) {
        // Il modulo chiede mentre si scrive: il limite è largo, ferma solo chi prova migliaia di nomi
        limitatore.consuma(Regola.USERNAME_DISPONIBILE, IndirizzoDiRete.di(httpRichiesta));
        return accountService.usernameDisponibile(username);
    }
}
