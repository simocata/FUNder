package com.funder.backend.account;

import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.account.dto.RegistrazioneRequest;
import com.funder.backend.account.dto.UsernameDisponibileResponse;
import com.funder.backend.account.dto.VerificaEmailRequest;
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

    @PostMapping("/registrazione")
    @ResponseStatus(HttpStatus.CREATED)
    public MioAccountResponse registrazione(@Valid @RequestBody RegistrazioneRequest richiesta) {
        return accountService.registra(richiesta);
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
