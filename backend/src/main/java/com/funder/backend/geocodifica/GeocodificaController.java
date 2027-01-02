package com.funder.backend.geocodifica;

import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.sicurezza.IndirizzoDiRete;
import com.funder.backend.sicurezza.Limitatore;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** "Dove si trova questo indirizzo / questa città?" Pubblico: serve anche a chi cerca senza account. */
@RestController
@RequestMapping("/api/geocodifica")
@RequiredArgsConstructor
public class GeocodificaController {

    private final Geocoder geocoder;
    private final Limitatore limitatore;
    private final Suggeritore suggeritore;

    @GetMapping
    public Geocoder.Posizione cerca(@RequestParam("q") String testo, HttpServletRequest richiesta) {
        String pulito = testo == null ? "" : testo.strip();
        if (pulito.length() < 3 || pulito.length() > 200) {
            throw ErroreApplicazione.datiNonValidi("TESTO_NON_VALIDO", "Scrivi da 3 a 200 caratteri", "q");
        }
        limitatore.consuma(Limitatore.Regola.RICERCA_LUOGHI, IndirizzoDiRete.di(richiesta));
        return geocoder.cerca(pulito).orElseThrow(() ->
                ErroreApplicazione.nonTrovato("LUOGO_NON_TROVATO", "Non trovo questo luogo: prova a scriverlo in un altro modo"));
    }

    /** I luoghi da proporre mentre si scrive (modulo evento e campo «Dove» della home). Pubblico, con un limite per indirizzo. */
    @GetMapping("/suggerimenti")
    public List<Suggeritore.Suggerimento> suggerimenti(@RequestParam("q") String testo, HttpServletRequest richiesta) {
        String pulito = testo.strip();
        if (pulito.length() < 3 || pulito.length() > 200) {
            throw ErroreApplicazione.datiNonValidi("TESTO_NON_VALIDO", "Scrivi da 3 a 200 caratteri", "q");
        }
        limitatore.consuma(Limitatore.Regola.SUGGERIMENTI_LUOGHI, IndirizzoDiRete.di(richiesta));
        return suggeritore.suggerisci(pulito);
    }

    /** "In che città sono?", per la frase "Eventi entro 25 km da Milano". Pubblico come la ricerca. */
    @GetMapping("/citta")
    public Citta citta(@RequestParam("lat") double latitudine, @RequestParam("lng") double longitudine,
                       HttpServletRequest richiesta) {
        if (!(Math.abs(latitudine) <= 90 && Math.abs(longitudine) <= 180)) {
            throw ErroreApplicazione.datiNonValidi("POSIZIONE_NON_VALIDA", "Posizione non valida", "lat");
        }
        limitatore.consuma(Limitatore.Regola.RICERCA_LUOGHI, IndirizzoDiRete.di(richiesta));
        return geocoder.citta(latitudine, longitudine).map(Citta::new).orElseThrow(() ->
                ErroreApplicazione.nonTrovato("LUOGO_NON_TROVATO", "Non so in che città sei"));
    }

    public record Citta(String nome) {
    }
}
