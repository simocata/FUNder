package com.funder.backend.evento;

import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.dto.EventoRequest;
import com.funder.backend.evento.dto.EventoResponse;
import com.funder.backend.sicurezza.IndirizzoDiRete;
import com.funder.backend.sicurezza.Limitatore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;
    private final Limitatore limitatore;

    /** Ricerca pubblica: GET /api/eventi?categorie=musica,bere&prezzoMax=15&dal=...&al=...&lat=45.4&lng=9.2&raggioKm=10&pagina=0 */
    @GetMapping("/api/eventi")
    public Pagina<EventoResponse> cerca(
            @RequestParam(required = false) List<String> categorie,
            @RequestParam(required = false) BigDecimal prezzoMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant al,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double raggioKm,
            @RequestParam(defaultValue = "0") int pagina) {
        return eventoService.cerca(categorie, prezzoMax, dal, al, q, lat, lng, raggioKm, pagina);
    }

    /** Gli stessi filtri dell'elenco, ma per la mappa: tutti i puntini (fino a 300) senza pagine. */
    @GetMapping("/api/eventi/mappa")
    public List<EventoService.PuntoMappa> mappa(
            @RequestParam(required = false) List<String> categorie,
            @RequestParam(required = false) BigDecimal prezzoMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant al,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double raggioKm) {
        return eventoService.cercaPerMappa(categorie, prezzoMax, dal, al, q, lat, lng, raggioKm);
    }

    /** In fondo a un evento: altri eventi simili (stesse categorie). */
    @GetMapping("/api/eventi/popolari")
    public List<EventoResponse> popolari() {
        return eventoService.popolari();
    }

    @GetMapping("/api/me/per-te")
    public List<EventoResponse> perTe(Authentication autenticazione) {
        return eventoService.perTe(Long.parseLong(autenticazione.getName()));
    }

    @GetMapping("/api/eventi/{id}/simili")
    public List<EventoResponse> simili(@PathVariable long id) {
        return eventoService.simili(id);
    }

    @GetMapping("/api/eventi/{id}")
    public EventoResponse dettaglio(@PathVariable long id, Authentication autenticazione) {
        boolean admin = chi(autenticazione) != null && autenticazione.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return eventoService.dettaglio(id, chi(autenticazione), admin);
    }

    /**
     * Pubblica un evento. Richiesta "multipart": una parte "evento" (JSON con i dati) e da 1 a 3 parti "foto" (file).
     */
    @PostMapping(value = "/api/eventi", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EventoResponse> crea(@Valid @RequestPart("evento") EventoRequest richiesta,
                                               @RequestPart(value = "foto", required = false) List<MultipartFile> foto,
                                               Authentication autenticazione, UriComponentsBuilder uri) {
        limitatore.consuma(Limitatore.Regola.PUBBLICAZIONI, autenticazione.getName());
        EventoResponse creato = eventoService.crea(chi(autenticazione), richiesta, senzaVuoti(foto));
        return ResponseEntity.created(uri.path("/api/eventi/{id}").build(creato.id())).body(creato);
    }

    /** Modifica: come la pubblicazione, più "tieniFoto" = gli id delle foto già presenti da mantenere. */
    @PutMapping(value = "/api/eventi/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EventoResponse modifica(@PathVariable long id, @Valid @RequestPart("evento") EventoRequest richiesta,
                                   @RequestParam(value = "tieniFoto", required = false) List<Long> tieniFoto,
                                   @RequestPart(value = "foto", required = false) List<MultipartFile> foto,
                                   Authentication autenticazione) {
        limitatore.consuma(Limitatore.Regola.MODIFICHE_EVENTI, autenticazione.getName());
        return eventoService.modifica(id, chi(autenticazione), richiesta,
                tieniFoto == null ? List.of() : tieniFoto, senzaVuoti(foto));
    }

    @DeleteMapping("/api/eventi/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancella(@PathVariable long id, Authentication autenticazione) {
        eventoService.cancella(id, chi(autenticazione));
    }

    @GetMapping("/api/me/eventi")
    public Pagina<EventoResponse> mieiEventi(@RequestParam(defaultValue = "0") int pagina,
                                             Authentication autenticazione) {
        return eventoService.mieiEventi(chi(autenticazione), pagina);
    }

    @PutMapping("/api/eventi/{id}/preferito")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mettiCuore(@PathVariable long id, Authentication autenticazione) {
        eventoService.mettiCuore(id, chi(autenticazione));
    }

    @DeleteMapping("/api/eventi/{id}/preferito")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void togliCuore(@PathVariable long id, Authentication autenticazione) {
        eventoService.togliCuore(id, chi(autenticazione));
    }

    /** quando: "in-arrivo" (di base) o "passati". */
    @GetMapping("/api/me/preferiti")
    public Pagina<EventoResponse> preferiti(@RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "in-arrivo") String quando, Authentication autenticazione) {
        return eventoService.preferiti(chi(autenticazione), pagina, "passati".equals(quando));
    }

    /** Solo gli id, per colorare i cuori nelle carte. */
    @GetMapping("/api/me/preferiti/id")
    public List<Long> idPreferiti(Authentication autenticazione) {
        return eventoService.idPreferiti(chi(autenticazione));
    }

    /** Conta una visita: dallo stesso indirizzo, sullo stesso evento, una ogni mezz'ora. */
    @PostMapping("/api/eventi/{id}/visita")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void visita(@PathVariable long id, Authentication autenticazione, HttpServletRequest richiesta) {
        eventoService.controllaEsiste(id); // prima: un evento inventato non deve occupare posto nei conteggi
        // (la chiave comprende chi guarda: la visita di chi organizza non "brucia" quella di un altro sullo stesso computer)
        limitatore.consuma(Limitatore.Regola.VISITA_EVENTO, IndirizzoDiRete.di(richiesta) + ":" + id + ":" + chi(autenticazione));
        eventoService.visita(id, chi(autenticazione));
    }

    /** I browser mandano una parte vuota quando non si sceglie nessun file: la ignoriamo. */
    private static List<MultipartFile> senzaVuoti(List<MultipartFile> foto) {
        return foto == null ? List.of() : foto.stream().filter(f -> !f.isEmpty()).toList();
    }

    /** L'id dell'account loggato, oppure null per i visitatori. */
    private static Long chi(Authentication autenticazione) {
        if (autenticazione == null || autenticazione instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(autenticazione.getName());
    }
}
