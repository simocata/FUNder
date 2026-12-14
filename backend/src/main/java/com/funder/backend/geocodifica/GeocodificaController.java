package com.funder.backend.geocodifica;

import com.funder.backend.comune.ErroreApplicazione;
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

    @GetMapping
    public Geocoder.Posizione cerca(@RequestParam("q") String testo) {
        String pulito = testo == null ? "" : testo.strip();
        if (pulito.length() < 3 || pulito.length() > 200) {
            throw ErroreApplicazione.datiNonValidi("TESTO_NON_VALIDO", "Scrivi da 3 a 200 caratteri", "q");
        }
        return geocoder.cerca(pulito).orElseThrow(() ->
                ErroreApplicazione.nonTrovato("LUOGO_NON_TROVATO", "Non trovo questo luogo: prova a scriverlo in un altro modo"));
    }
}
