package com.funder.backend.geocodifica;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Lettura delle risposte di Photon (senza internet: la risposta è scritta qui). */
class SuggeritorePhotonTest {

    private static Map<String, Object> posto(Map<String, Object> dati) {
        return Map.of("properties", dati, "geometry", Map.of("coordinates", List.of(9.19, 45.46)));
    }

    @Test
    void localeViaEDoppioni() {
        var locale = posto(Map.of("name", "Pub Da Mario", "street", "Via Roma", "housenumber", "12", "city", "Milano"));
        var via = posto(Map.of("name", "Via Torino", "osm_key", "highway", "city", "Milano"));

        var trovati = SuggeritorePhoton.leggi(Map.of("features", List.of(locale, via, via)));

        assertThat(trovati).containsExactly(
                new Suggeritore.Suggerimento("Pub Da Mario", "Via Roma 12, Milano", 45.46, 9.19),
                new Suggeritore.Suggerimento("", "Via Torino, Milano", 45.46, 9.19));
    }

    @Test
    void rispostaVuota() {
        assertThat(SuggeritorePhoton.leggi(null)).isEmpty();
        assertThat(SuggeritorePhoton.leggi(Map.of("features", List.of()))).isEmpty();
    }
}
