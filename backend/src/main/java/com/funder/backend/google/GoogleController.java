package com.funder.backend.google;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountCollegatiService;
import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.sicurezza.IndirizzoDiRete;
import com.funder.backend.sicurezza.Limitatore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/google")
@RequiredArgsConstructor
public class GoogleController {

    private final GoogleService googleService;
    private final VerificatoreGoogle verificatore;
    private final AccountCollegatiService accountCollegati;
    private final Limitatore limitatore;

    /** Il sito chiede: "c'è l'accesso con Google?" (clientId è null se è spento). Un ID cliente non è un segreto. */
    @GetMapping("/config")
    public ConfigurazioneGoogle configurazione() {
        return new ConfigurazioneGoogle(verificatore.attivo() ? verificatore.clientId() : null);
    }

    @PostMapping
    public MioAccountResponse accedi(@Valid @RequestBody GoogleRequest richiesta, HttpServletRequest http,
                                     HttpServletResponse risposta) {
        limitatore.consuma(Limitatore.Regola.ACCESSO_GOOGLE, IndirizzoDiRete.di(http));
        Account account = googleService.accedi(richiesta.credenziale());
        accountCollegati.accedi(account, Boolean.TRUE.equals(richiesta.aggiungi()), http, risposta);
        return MioAccountResponse.da(account);
    }

    public record ConfigurazioneGoogle(String clientId) {
    }

    public record GoogleRequest(
            @NotBlank(message = "Manca il codice di Google")
            @Size(max = 4096, message = "Il codice di Google è troppo lungo")
            String credenziale,
            Boolean aggiungi) {
    }
}
