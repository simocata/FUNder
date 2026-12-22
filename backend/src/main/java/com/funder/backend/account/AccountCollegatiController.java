package com.funder.backend.account;

import com.funder.backend.account.AccountCollegatiService.AccountCollegato;
import com.funder.backend.account.dto.MioAccountResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Il menu «Cambia account»: elenco, cambio e «esci solo da questo». Serve il login. */
@RestController
@RequestMapping("/api/me/account-collegati")
@RequiredArgsConstructor
public class AccountCollegatiController {

    private final AccountCollegatiService service;

    @GetMapping
    public List<AccountCollegato> elenco(HttpServletRequest richiesta) {
        return service.elenco(richiesta);
    }

    @PostMapping("/cambia")
    public MioAccountResponse cambia(@Valid @RequestBody CambiaRequest corpo, HttpServletRequest richiesta,
                                     HttpServletResponse risposta) {
        return service.cambia(corpo.id(), richiesta, risposta);
    }

    /** 200 con l'account a cui si è passati, oppure 204 se non ne restavano altri (logout). */
    @PostMapping("/esci")
    public ResponseEntity<MioAccountResponse> esci(HttpServletRequest richiesta, HttpServletResponse risposta) {
        return service.esciDaQuesto(richiesta, risposta)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    public record CambiaRequest(@NotNull(message = "Manca l'account") Long id) {
    }
}
