package com.funder.backend.assistenza;

import com.funder.backend.sicurezza.IndirizzoDiRete;
import com.funder.backend.sicurezza.Limitatore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Chi usa il sito scrive e segnala; l'admin (sotto /api/admin) legge e risponde. */
@RestController
@RequiredArgsConstructor
public class AssistenzaController {

    private final AssistenzaService assistenza;
    private final Limitatore limitatore;

    public record Messaggio(
            @NotBlank(message = "Scrivi la tua email") @Email(message = "L'email non è valida")
            @Size(max = 254, message = "L'email è troppo lunga") String email,
            @NotBlank(message = "Scrivi l'oggetto") @Size(max = 120, message = "L'oggetto può avere al massimo 120 caratteri")
            String oggetto,
            @NotBlank(message = "Scrivi il messaggio") @Size(max = 3000, message = "Il messaggio può avere al massimo 3000 caratteri")
            String testo) {
    }

    public record Segnalazione(
            @NotBlank(message = "Scegli il motivo") String motivo,
            @Size(max = 1000, message = "Puoi scrivere al massimo 1000 caratteri") String dettagli) {
    }

    public record Risposta(
            @NotBlank(message = "Scrivi la risposta") @Size(max = 3000, message = "La risposta può avere al massimo 3000 caratteri")
            String testo) {
    }

    @PostMapping("/api/assistenza")
    @ResponseStatus(HttpStatus.CREATED)
    public void scrivi(@Valid @RequestBody Messaggio messaggio, HttpServletRequest richiesta) {
        limitatore.consuma(Limitatore.Regola.MESSAGGI_ASSISTENZA, IndirizzoDiRete.di(richiesta));
        assistenza.scrivi(messaggio);
    }

    @PostMapping("/api/eventi/{id}/segnalazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public void segnala(@PathVariable long id, @Valid @RequestBody Segnalazione segnalazione, Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.SEGNALAZIONI, autenticazione.getName());
        assistenza.segnala(id, Long.parseLong(autenticazione.getName()), segnalazione);
    }

    @PostMapping("/api/eventi/{id}/domande/{domanda}/segnalazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public void segnalaCommento(@PathVariable long id, @PathVariable long domanda,
            @Valid @RequestBody Segnalazione segnalazione, Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.SEGNALAZIONI, autenticazione.getName());
        assistenza.segnalaCommento(id, domanda, Long.parseLong(autenticazione.getName()), segnalazione);
    }

    @PostMapping("/api/eventi/{id}/recensioni/{username}/segnalazioni")
    @ResponseStatus(HttpStatus.CREATED)
    public void segnalaRecensione(@PathVariable long id, @PathVariable String username,
            @Valid @RequestBody Segnalazione segnalazione, Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.SEGNALAZIONI, autenticazione.getName());
        assistenza.segnalaRecensione(id, username, Long.parseLong(autenticazione.getName()), segnalazione);
    }

    @GetMapping("/api/admin/riepilogo")
    public AssistenzaService.Riepilogo riepilogo() {
        return assistenza.riepilogo();
    }

    @GetMapping("/api/admin/segnalazioni")
    public List<AssistenzaService.SegnalazioneAdmin> segnalazioni() {
        return assistenza.segnalazioniAperte();
    }

    @PostMapping("/api/admin/segnalazioni/{id}/risolta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void risolvi(@PathVariable long id) {
        assistenza.risolvi(id);
    }

    @DeleteMapping("/api/admin/segnalazioni/{id}/contenuto")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancellaContenuto(@PathVariable long id) {
        assistenza.cancellaContenuto(id);
    }

    @GetMapping("/api/admin/messaggi")
    public List<AssistenzaService.MessaggioAdmin> messaggi() {
        return assistenza.messaggi();
    }

    @PostMapping("/api/admin/messaggi/{id}/risposta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rispondi(@PathVariable long id, @Valid @RequestBody Risposta risposta) {
        assistenza.rispondi(id, risposta.testo().strip());
    }
}
