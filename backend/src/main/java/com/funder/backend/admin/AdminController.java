package com.funder.backend.admin;

import com.funder.backend.admin.dto.AttivaCategoriaRequest;
import com.funder.backend.admin.dto.CategoriaAdminResponse;
import com.funder.backend.admin.dto.CategoriaRequest;
import com.funder.backend.admin.dto.SospensioneRequest;
import com.funder.backend.admin.dto.UtenteAdminResponse;
import com.funder.backend.admin.dto.VerificaRequest;
import com.funder.backend.admin.dto.VisibilitaRequest;
import com.funder.backend.comune.Pagina;
import com.funder.backend.evento.EventoService;
import com.funder.backend.evento.dto.EventoResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Tutto sotto /api/admin: la sicurezza lo lascia passare solo al ruolo ADMIN. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final EventoService eventoService;
    private final StatisticheService statisticheService;

    @GetMapping("/statistiche")
    public StatisticheService.Statistiche statistiche(@RequestParam(defaultValue = "30") int giorni) {
        return statisticheService.statistiche(giorni);
    }

    @GetMapping("/eventi")
    public Pagina<EventoResponse> eventi(@RequestParam(defaultValue = "0") int pagina) {
        return eventoService.tuttiPerAdmin(pagina);
    }

    @PatchMapping("/eventi/{id}/visibilita")
    public EventoResponse visibilita(@PathVariable long id, @Valid @RequestBody VisibilitaRequest richiesta) {
        return eventoService.impostaVisibilita(id, richiesta.visibile());
    }

    @DeleteMapping("/eventi/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancellaEvento(@PathVariable long id) {
        eventoService.cancellaComeAdmin(id);
    }

    @GetMapping("/utenti")
    public Pagina<UtenteAdminResponse> utenti(@RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "0") int pagina) {
        return adminService.utenti(q, pagina);
    }

    @PatchMapping("/utenti/{id}/sospensione")
    public UtenteAdminResponse sospendi(@PathVariable long id, @Valid @RequestBody SospensioneRequest richiesta,
                                        Authentication autenticazione) {
        return adminService.sospendi(Long.parseLong(autenticazione.getName()), id, richiesta.sospeso());
    }

    /** Mette o toglie la spunta "organizzatore verificato". */
    @PatchMapping("/utenti/{id}/verificato")
    public UtenteAdminResponse verifica(@PathVariable long id, @Valid @RequestBody VerificaRequest richiesta) {
        return adminService.verifica(id, richiesta.verificato());
    }

    @GetMapping("/categorie")
    public List<CategoriaAdminResponse> categorie() {
        return adminService.categorie();
    }

    @PostMapping("/categorie")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaAdminResponse creaCategoria(@Valid @RequestBody CategoriaRequest richiesta) {
        return adminService.creaCategoria(richiesta.nome());
    }

    @PatchMapping("/categorie/{id}")
    public CategoriaAdminResponse attivaCategoria(@PathVariable long id, @Valid @RequestBody AttivaCategoriaRequest richiesta) {
        return adminService.attivaCategoria(id, richiesta.attiva());
    }
}
