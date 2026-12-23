package com.funder.backend.avvisi;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Avvisami se cambia" sulla pagina di un evento (solo da loggati). */
@RestController
@RequiredArgsConstructor
public class CampanellaEventoController {

    private final CampanellaEventoService servizio;

    @GetMapping("/api/eventi/{id}/campanella")
    public CampanellaEventoService.Stato stato(@PathVariable long id, Authentication autenticazione) {
        return servizio.stato(id, Long.parseLong(autenticazione.getName()));
    }

    @PutMapping("/api/eventi/{id}/campanella")
    public CampanellaEventoService.Stato accendi(@PathVariable long id, Authentication autenticazione) {
        return servizio.cambia(id, Long.parseLong(autenticazione.getName()), true);
    }

    @DeleteMapping("/api/eventi/{id}/campanella")
    public CampanellaEventoService.Stato spegni(@PathVariable long id, Authentication autenticazione) {
        return servizio.cambia(id, Long.parseLong(autenticazione.getName()), false);
    }
}
