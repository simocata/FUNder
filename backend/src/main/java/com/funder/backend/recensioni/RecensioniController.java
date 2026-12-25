package com.funder.backend.recensioni;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

/** Le recensioni: leggerle è libero, scriverle richiede l'accesso. */
@RestController
@RequiredArgsConstructor
public class RecensioniController {

    private final RecensioniService servizio;

    public record Voto(
            @NotNull(message = "Scegli da 1 a 5 stelle")
            @Min(value = 1, message = "Scegli da 1 a 5 stelle")
            @Max(value = 5, message = "Scegli da 1 a 5 stelle")
            Integer voto,
            @Size(max = 500, message = "Al massimo 500 caratteri")
            String testo) {
    }

    @GetMapping("/api/eventi/{id}/recensioni")
    public RecensioniService.RecensioniEvento evento(@PathVariable long id, Authentication autenticazione) {
        return servizio.evento(id, chi(autenticazione), èAdmin(autenticazione));
    }

    @PutMapping("/api/eventi/{id}/recensione")
    public RecensioniService.RecensioniEvento vota(@PathVariable long id, @Valid @RequestBody Voto voto,
            Authentication autenticazione) {
        return servizio.vota(id, chi(autenticazione), voto.voto(), voto.testo());
    }

    @DeleteMapping("/api/eventi/{id}/recensione")
    public RecensioniService.RecensioniEvento togli(@PathVariable long id, Authentication autenticazione) {
        return servizio.togli(id, chi(autenticazione));
    }

    @GetMapping("/api/profili/{username}/recensioni")
    public RecensioniService.RecensioniProfilo profilo(@PathVariable String username, Authentication autenticazione) {
        return servizio.profilo(username, chi(autenticazione), èAdmin(autenticazione));
    }

    /** Solo quelle rimaste sul profilo dopo che l'evento è stato cancellato: le altre si tolgono dall'evento. */
    @DeleteMapping("/api/recensioni/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void togliRimasta(@PathVariable long id, Authentication autenticazione) {
        servizio.togliRimasta(id, chi(autenticazione), èAdmin(autenticazione));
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
