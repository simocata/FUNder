package com.funder.backend.account;

import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.sicurezza.GestoreSessione;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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

    /** "Rimandami l'email di conferma". */
    @PostMapping("/reinvia-verifica")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reinviaVerifica(Authentication autenticazione) {
        accountService.reinviaVerifica(Long.parseLong(autenticazione.getName()));
    }

    @PostMapping("/completa-registrazione")
    public MioAccountResponse completaRegistrazione(@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
                                                    com.funder.backend.account.dto.CompletaRegistrazioneRequest richiesta,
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
