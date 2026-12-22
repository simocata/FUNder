package com.funder.backend.avvisi;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** La campanella: gli avvisi di chi ha fatto login. */
@RestController
@RequiredArgsConstructor
public class NotificheController {

    private final AvvisiService avvisi;

    @GetMapping("/api/me/notifiche")
    public AvvisiService.Campanella campanella(Authentication autenticazione) {
        return avvisi.campanella(Long.parseLong(autenticazione.getName()));
    }

    @PostMapping("/api/me/notifiche/lette")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lette(Authentication autenticazione) {
        avvisi.segnaLette(Long.parseLong(autenticazione.getName()));
    }
}
