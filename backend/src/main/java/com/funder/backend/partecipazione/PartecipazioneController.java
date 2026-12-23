package com.funder.backend.partecipazione;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PartecipazioneController {

    private final PartecipazioneService servizio;

    public record Risposta(String risposta) {
    }

    /** Pubblico: i numeri li vedono tutti, l'elenco dei nomi solo chi organizza e l'admin. */
    @GetMapping("/api/eventi/{id}/partecipazione")
    public PartecipazioneService.Situazione situazione(@PathVariable long id, Authentication autenticazione) {
        boolean admin = chi(autenticazione) != null && autenticazione.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return servizio.situazione(id, chi(autenticazione), admin);
    }

    /** Pubblico: quante persone ci vanno e le facce di chi ha scelto di mostrarsi (da loggati, anche quelle che seguo). */
    @GetMapping("/api/eventi/{id}/chi-ci-va")
    public PartecipazioneService.ChiCiVa chiCiVa(@PathVariable long id, Authentication autenticazione) {
        return servizio.chiCiVa(id, chi(autenticazione));
    }

    /** Per le schede: evento → le persone che seguo e ci vanno (solo chi ha scelto di farsi vedere). */
    @GetMapping("/api/me/seguiti-ci-vanno")
    public java.util.Map<Long, java.util.List<PartecipazioneService.Faccia>> seguitiCheCiVanno(Authentication autenticazione) {
        return servizio.seguitiCheCiVanno(Long.parseLong(autenticazione.getName()));
    }

    @PutMapping("/api/eventi/{id}/partecipazione")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rispondi(@PathVariable long id, @RequestBody Risposta richiesta, Authentication autenticazione) {
        servizio.rispondi(id, chi(autenticazione), richiesta.risposta());
    }

    @DeleteMapping("/api/eventi/{id}/partecipazione")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ritira(@PathVariable long id, Authentication autenticazione) {
        servizio.ritira(id, chi(autenticazione));
    }

    private static Long chi(Authentication autenticazione) {
        if (autenticazione == null || autenticazione instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(autenticazione.getName());
    }
}
