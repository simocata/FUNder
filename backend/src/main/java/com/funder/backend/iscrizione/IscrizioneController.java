package com.funder.backend.iscrizione;

import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
public class IscrizioneController {

    private final IscrizioneService servizio;
    private final com.funder.backend.evento.EventoService eventoService;
    private final com.funder.backend.avvisi.AvvisiService avvisi;
    private final com.funder.backend.sicurezza.Limitatore limitatore;

    public record Presenza(boolean presente) {
    }

    public record Messaggio(
            @jakarta.validation.constraints.NotBlank(message = "Scrivi il messaggio")
            @jakarta.validation.constraints.Size(max = 1000, message = "Il messaggio può avere al massimo 1000 caratteri")
            String testo) {
    }

    public record Inviati(int destinatari) {
    }

    public record Richiesta(Integer persone) {
    }

    /** Pubblico: i posti li vedono tutti; l'elenco solo chi organizza e l'admin. */
    @GetMapping("/api/eventi/{id}/iscrizione")
    public IscrizioneService.Situazione situazione(@PathVariable long id, Authentication autenticazione) {
        return servizio.situazione(id, chi(autenticazione), èAdmin(autenticazione));
    }

    @PutMapping("/api/eventi/{id}/iscrizione")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void iscrivi(@PathVariable long id, @RequestBody Richiesta richiesta, Authentication autenticazione) {
        limitatore.consuma(com.funder.backend.sicurezza.Limitatore.Regola.ISCRIZIONI, String.valueOf(chi(autenticazione)));
        servizio.iscrivi(id, chi(autenticazione), richiesta.persone() == null ? 1 : richiesta.persone());
    }

    @DeleteMapping("/api/eventi/{id}/iscrizione")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disdici(@PathVariable long id, Authentication autenticazione) {
        servizio.disdici(id, chi(autenticazione));
    }

    @PutMapping("/api/eventi/{id}/iscrizioni/{username}/presente")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void presente(@PathVariable long id, @PathVariable String username, @RequestBody Presenza richiesta,
                         Authentication autenticazione) {
        servizio.segnaPresente(id, username, richiesta.presente(), chi(autenticazione), èAdmin(autenticazione));
    }

    /** Chi organizza scrive a iscritti e a chi ha detto "Ci vado" (al massimo 5 messaggi al giorno per evento). */
    @org.springframework.web.bind.annotation.PostMapping("/api/eventi/{id}/messaggio")
    public Inviati messaggio(@PathVariable long id, @jakarta.validation.Valid @RequestBody Messaggio richiesta,
                             Authentication autenticazione) {
        long io = chi(autenticazione);
        eventoService.controllaProprietario(id, io);
        limitatore.consuma(com.funder.backend.sicurezza.Limitatore.Regola.MESSAGGI_ISCRITTI, io + ":" + id);
        return new Inviati(avvisi.messaggioAgliIscritti(id, richiesta.testo().strip()));
    }

    /** Il file per Excel: punto e virgola come separatore (come lo vuole Excel in italiano), con il BOM per gli accenti. */
    @GetMapping("/api/eventi/{id}/iscrizioni.csv")
    public ResponseEntity<byte[]> csv(@PathVariable long id, Authentication autenticazione) {
        List<IscrizioneService.Iscritto> iscritti = servizio.elencoPerChiOrganizza(id, chi(autenticazione), èAdmin(autenticazione));
        StringBuilder testo = new StringBuilder("\uFEFFNome;Username;Email;Persone;Stato;Iscritto il;Presente\r\n");
        for (IscrizioneService.Iscritto i : iscritti) {
            testo.append(String.join(";", cella(i.nome() == null ? "" : i.nome()), cella(i.username()), cella(i.email()),
                    String.valueOf(i.persone()), i.inAttesa() ? "In attesa" : "Iscritto",
                    IscrizioneService.quandoBreve(i.creatoIl()), i.presente() ? "Sì" : "")).append("\r\n");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("iscritti-evento-" + id + ".csv").build().toString())
                .body(testo.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Una cella del CSV tra virgolette. Se comincia con = + - @ Excel la prenderebbe per una formula
     * (un nome scelto da chi si iscrive potrebbe eseguire qualcosa sul computer di chi apre il file): si anticipa un apice.
     */
    static String cella(String valore) {
        String pulito = valore.replaceAll("[\\r\\n]+", " ");
        if (!pulito.isEmpty() && "=+-@\t".indexOf(pulito.charAt(0)) >= 0) {
            pulito = "'" + pulito;
        }
        return "\"" + pulito.replace("\"", "\"\"") + "\"";
    }

    private static boolean èAdmin(Authentication autenticazione) {
        return chi(autenticazione) != null && autenticazione.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private static Long chi(Authentication autenticazione) {
        if (autenticazione == null || autenticazione instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(autenticazione.getName());
    }
}
