package com.funder.backend.account;

import com.funder.backend.account.dto.LoginRequest;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.account.dto.RegistrazioneRequest;
import com.funder.backend.account.dto.UsernameDisponibileResponse;
import com.funder.backend.account.dto.VerificaEmailRequest;
import com.funder.backend.sicurezza.GestoreSessione;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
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

    @PostMapping("/registrazione")
    @ResponseStatus(HttpStatus.CREATED)
    public MioAccountResponse registrazione(@Valid @RequestBody RegistrazioneRequest richiesta) {
        return accountService.registra(richiesta);
    }

    @PostMapping("/login")
    public MioAccountResponse login(@Valid @RequestBody LoginRequest richiesta,
                                    HttpServletRequest httpRichiesta, HttpServletResponse httpRisposta) {
        Account account = accountService.autentica(richiesta.identificativo(), richiesta.password());
        gestoreSessione.avvia(account.getId(), account.getRuolo().name(), httpRichiesta, httpRisposta);
        return MioAccountResponse.da(account);
    }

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

    @GetMapping("/username-disponibile")
    public UsernameDisponibileResponse usernameDisponibile(@RequestParam String username) {
        return accountService.usernameDisponibile(username);
    }
}
