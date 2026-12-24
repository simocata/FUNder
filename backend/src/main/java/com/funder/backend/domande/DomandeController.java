package com.funder.backend.domande;

import com.funder.backend.sicurezza.Limitatore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Commenti e domande sotto un evento, con le risposte di chi organizza. Leggerli è libero, il resto richiede l'accesso. */
@RestController
@RequiredArgsConstructor
public class DomandeController {

    private final DomandeService servizio;
    private final Limitatore limitatore;

    public record NuovaDomanda(
            @NotBlank(message = "Scrivi il commento")
            @Size(min = 3, max = 300, message = "Il commento deve avere da 3 a 300 caratteri")
            String testo) {
    }

    public record Risposta(
            @NotBlank(message = "Scrivi la risposta")
            @Size(max = 1000, message = "La risposta può avere al massimo 1000 caratteri")
            String testo) {
    }

    @GetMapping("/api/eventi/{id}/domande")
    public DomandeService.Domande elenco(@PathVariable long id, Authentication autenticazione) {
        return servizio.elenco(id, chi(autenticazione), èAdmin(autenticazione));
    }

    @PostMapping("/api/eventi/{id}/domande")
    public DomandeService.Domande chiedi(@PathVariable long id, @Valid @RequestBody NuovaDomanda domanda,
            Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.DOMANDE, autenticazione.getName());
        return servizio.chiedi(id, chi(autenticazione), domanda.testo());
    }

    @PutMapping("/api/eventi/{id}/domande/{domanda}/risposta")
    public DomandeService.Domande rispondi(@PathVariable long id, @PathVariable long domanda,
            @Valid @RequestBody Risposta risposta, Authentication autenticazione) {
        return servizio.rispondi(id, domanda, chi(autenticazione), risposta.testo());
    }

    @DeleteMapping("/api/eventi/{id}/domande/{domanda}")
    public DomandeService.Domande cancella(@PathVariable long id, @PathVariable long domanda, Authentication autenticazione) {
        return servizio.cancella(id, domanda, chi(autenticazione), èAdmin(autenticazione));
    }

    private static Long chi(Authentication autenticazione) {
        if (autenticazione == null || autenticazione instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(autenticazione.getName());
    }

    private static boolean èAdmin(Authentication autenticazione) {
        return autenticazione != null && autenticazione.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
