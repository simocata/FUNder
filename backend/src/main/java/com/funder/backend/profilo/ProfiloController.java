package com.funder.backend.profilo;

import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.dto.EventoResponse;
import com.funder.backend.profilo.dto.EliminaAccountRequest;
import com.funder.backend.profilo.dto.ProfiloRequest;
import com.funder.backend.profilo.dto.ProfiloResponse;
import com.funder.backend.sicurezza.Limitatore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class ProfiloController {

    private final ProfiloService profiloService;
    private final com.funder.backend.sicurezza.GestoreSessione gestoreSessione;
    private final Limitatore limitatore;

    // ── Pubblico ──

    @GetMapping("/api/profili/{username}")
    public ProfiloResponse profilo(@PathVariable String username, Authentication autenticazione) {
        return profiloService.profilo(username, chi(autenticazione));
    }

    @GetMapping("/api/profili/{username}/eventi")
    public Pagina<EventoResponse> eventi(@PathVariable String username, @RequestParam(defaultValue = "0") int pagina) {
        return profiloService.eventi(username, pagina);
    }

    // ── Segui (solo loggati) ──

    @GetMapping("/api/profili/{username}/seguaci")
    public java.util.List<SegueRepository.ProfiloBreve> seguaci(@PathVariable String username) {
        return profiloService.seguaci(username);
    }

    @GetMapping("/api/profili/{username}/seguiti")
    public java.util.List<SegueRepository.ProfiloBreve> seguiti(@PathVariable String username) {
        return profiloService.seguiti(username);
    }

    @GetMapping("/api/profili/{username}/passati")
    public Pagina<EventoResponse> passati(@PathVariable String username, @RequestParam(defaultValue = "0") int pagina) {
        return profiloService.passati(username, pagina);
    }

    @PostMapping("/api/profili/{username}/segui")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void segui(@PathVariable String username, Authentication autenticazione) {
        profiloService.segui(chi(autenticazione), username);
    }

    @DeleteMapping("/api/profili/{username}/segui")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void nonSeguire(@PathVariable String username, Authentication autenticazione) {
        profiloService.nonSeguire(chi(autenticazione), username);
    }

    /** La campanella del profilo: accesa = un avviso a ogni suo nuovo evento. */
    @PutMapping("/api/profili/{username}/campanella")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accendiCampanella(@PathVariable String username, Authentication autenticazione) {
        profiloService.campanella(chi(autenticazione), username, true);
    }

    @DeleteMapping("/api/profili/{username}/campanella")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void spegniCampanella(@PathVariable String username, Authentication autenticazione) {
        profiloService.campanella(chi(autenticazione), username, false);
    }

    @GetMapping("/api/eventi/seguiti")
    public Pagina<EventoResponse> eventiDeiSeguiti(@RequestParam(defaultValue = "0") int pagina,
                                                   Authentication autenticazione) {
        return profiloService.eventiDeiSeguiti(chi(autenticazione), pagina);
    }

    // ── Il mio profilo ──

    @PatchMapping("/api/me/profilo")
    public MioAccountResponse modifica(@Valid @RequestBody ProfiloRequest richiesta, Authentication autenticazione) {
        return profiloService.modifica(chi(autenticazione), richiesta);
    }

    /** La foto profilo viaggia da sola: richiesta multipart con una parte "foto". */
    @PutMapping(value = "/api/me/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MioAccountResponse cambiaFoto(@RequestPart("foto") MultipartFile foto, Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.FOTO_PROFILO, autenticazione.getName());
        return profiloService.cambiaFoto(chi(autenticazione), foto);
    }

    @PutMapping(value = "/api/me/copertina", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MioAccountResponse cambiaCopertina(@RequestPart("foto") MultipartFile foto, Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.FOTO_PROFILO, autenticazione.getName());
        return profiloService.cambiaCopertina(Long.parseLong(autenticazione.getName()), foto);
    }

    @DeleteMapping("/api/me/copertina")
    public MioAccountResponse togliCopertina(Authentication autenticazione) {
        return profiloService.togliCopertina(Long.parseLong(autenticazione.getName()));
    }

    public record AvvisiRequest(Boolean nuoviEventi, Boolean promemoria, Boolean riepilogo, Boolean mostraPartecipazioni) {
    }

    @PatchMapping("/api/me/avvisi")
    public MioAccountResponse avvisi(@RequestBody AvvisiRequest richiesta, Authentication autenticazione) {
        return profiloService.avvisi(Long.parseLong(autenticazione.getName()), richiesta.nuoviEventi(),
                richiesta.promemoria(), richiesta.riepilogo(), richiesta.mostraPartecipazioni());
    }

    @DeleteMapping("/api/me/foto")
    public MioAccountResponse togliFoto(Authentication autenticazione) {
        return profiloService.togliFoto(chi(autenticazione));
    }

    /** Elimina il mio account (con la password per conferma) ed esce. */
    @DeleteMapping("/api/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void elimina(@Valid @RequestBody EliminaAccountRequest richiesta, Authentication autenticazione,
                        HttpServletRequest http, HttpServletResponse risposta) {
        // Qui si prova una password: stesso freno del login
        String chiElimina = autenticazione.getName();
        limitatore.consuma(Limitatore.Regola.ELIMINA_ACCOUNT, chiElimina);
        profiloService.elimina(chi(autenticazione), richiesta.password(), richiesta.conferma());
        limitatore.azzera(Limitatore.Regola.ELIMINA_ACCOUNT, chiElimina);
        gestoreSessione.chiudi(http, risposta);
    }

    private static Long chi(Authentication autenticazione) {
        if (autenticazione == null || autenticazione instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(autenticazione.getName());
    }
}
