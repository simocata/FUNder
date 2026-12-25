package com.funder.backend.account;

import com.funder.backend.account.dto.CambiaEmailRequest;
import com.funder.backend.account.dto.CambiaPasswordRequest;
import com.funder.backend.account.dto.CompletaRegistrazioneRequest;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.sicurezza.GestoreSessione;
import com.funder.backend.sicurezza.Limitatore;
import com.funder.backend.sicurezza.Limitatore.Regola;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Chi sono?": il sito lo chiama all'avvio per sapere se c'è un login valido. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final AccountService accountService;
    private final GestoreSessione gestoreSessione;
    private final Limitatore limitatore;

    /** "Rimandami l'email di conferma". */
    @PostMapping("/reinvia-verifica")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reinviaVerifica(Authentication autenticazione) {
        accountService.reinviaVerifica(Long.parseLong(autenticazione.getName()));
    }

    /** «Cambia password»: resta aperta solo la sessione di chi la sta cambiando. */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiaPassword(@Valid @RequestBody CambiaPasswordRequest richiesta, Authentication autenticazione,
                               HttpServletRequest http) {
        String chi = autenticazione.getName();
        limitatore.consuma(Regola.PASSWORD_ATTUALE, chi); // qui si prova una password: stesso freno del login
        accountService.cambiaPassword(Long.parseLong(chi), richiesta);
        limitatore.azzera(Regola.PASSWORD_ATTUALE, chi);
        gestoreSessione.chiudiAltre(Long.parseLong(chi), http);
    }

    /** «Cambia email»: manda il link al nuovo indirizzo. */
    @PostMapping("/cambia-email")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void cambiaEmail(@Valid @RequestBody CambiaEmailRequest richiesta, Authentication autenticazione) {
        String chi = autenticazione.getName();
        limitatore.consuma(Regola.CAMBIO_EMAIL, chi); // non si azzera: ogni richiesta manda un'email
        limitatore.consuma(Regola.PASSWORD_ATTUALE, chi);
        accountService.chiediCambioEmail(Long.parseLong(chi), richiesta);
        limitatore.azzera(Regola.PASSWORD_ATTUALE, chi);
    }

    @PostMapping("/completa-registrazione")
    public MioAccountResponse completaRegistrazione(@Valid @RequestBody CompletaRegistrazioneRequest richiesta,
                                                    Authentication autenticazione) {
        return accountService.completaRegistrazione(Long.parseLong(autenticazione.getName()), richiesta);
    }

    @GetMapping
    public MioAccountResponse io(Authentication autenticazione, HttpServletRequest richiesta,
                                 HttpServletResponse risposta) {
        return accountService.mioAccount(Long.parseLong(autenticazione.getName()))
                .orElseThrow(() -> {
                    // L'account è stato cancellato o sospeso mentre la sessione era ancora aperta
                    gestoreSessione.chiudi(richiesta, risposta);
                    return ErroreApplicazione.nonAutenticato("SESSIONE_NON_VALIDA", "Devi accedere per continuare");
                });
    }
}
