package com.funder.backend.dashboard;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService servizio;

    /** Solo i numeri dei propri eventi: l'id è sempre quello di chi ha fatto l'accesso. */
    @GetMapping("/api/me/dashboard")
    public DashboardService.Dashboard dashboard(@RequestParam(defaultValue = "30") int giorni, Authentication autenticazione) {
        return servizio.dashboard(Long.parseLong(autenticazione.getName()), giorni);
    }
}
