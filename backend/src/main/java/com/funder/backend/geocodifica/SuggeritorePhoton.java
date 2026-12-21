package com.funder.backend.geocodifica;

import com.funder.backend.comune.ErroreApplicazione;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Photon (photon.komoot.io): suggerimenti sui dati di OpenStreetMap, gratuiti con un uso moderato.
 * Passiamo dal backend così il servizio non vede l'indirizzo di rete di chi scrive.
 */
@Slf4j
@Component
public class SuggeritorePhoton implements Suggeritore {

    private static final int MASSIMO = 6;
    private static final int MAX_IN_MEMORIA = 500;
    /** Un rettangolo intorno all'Italia: senza, "via Roma" proporrebbe posti di mezzo mondo. */
    private static final String ITALIA = "6.6,35.4,18.6,47.1";

    private final RestClient client;
    private final Map<String, List<Suggerimento>> memoria = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<Suggerimento>> eldest) {
            return size() > MAX_IN_MEMORIA;
        }
    };

    public SuggeritorePhoton(@Value("${funder.suggerimenti.url}") String indirizzo,
                             @Value("${funder.geocodifica.user-agent}") String userAgent) {
        SimpleClientHttpRequestFactory fabbrica = new SimpleClientHttpRequestFactory();
        fabbrica.setConnectTimeout(3000);
        fabbrica.setReadTimeout(4000);
        this.client = RestClient.builder()
                .baseUrl(indirizzo)
                .requestFactory(fabbrica)
                .defaultHeader("User-Agent", userAgent)
                .build();
    }

    @Override
    public List<Suggerimento> suggerisci(String testo) {
        String chiave = testo.strip().toLowerCase(Locale.ROOT);
        synchronized (memoria) {
            List<Suggerimento> conosciuti = memoria.get(chiave);
            if (conosciuti != null) {
                return conosciuti;
            }
        }
        try {
            Map<String, Object> risposta = client.get()
                    .uri("/api/?q={q}&limit={limite}&bbox={bbox}", testo.strip(), MASSIMO, ITALIA)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            List<Suggerimento> trovati = leggi(risposta);
            synchronized (memoria) {
                memoria.put(chiave, trovati);
            }
            return trovati;
        } catch (RestClientException | IllegalArgumentException | ClassCastException e) {
            log.warn("Photon non ha risposto: {}", e.toString());
            throw ErroreApplicazione.nonDisponibile("GEOCODIFICA_NON_DISPONIBILE",
                    "I suggerimenti non sono disponibili: scrivi l'indirizzo per intero");
        }
    }

    /** Dalla risposta di Photon (GeoJSON) ai nostri suggerimenti, senza doppioni. */
    static List<Suggerimento> leggi(Map<String, Object> risposta) {
        if (risposta == null || !(risposta.get("features") instanceof List<?> elenco)) {
            return List.of();
        }
        var trovati = new LinkedHashMap<String, Suggerimento>();
        for (Object voce : elenco) {
            Map<?, ?> posto = (Map<?, ?>) voce;
            Map<?, ?> dati = (Map<?, ?>) posto.get("properties");
            List<?> punto = (List<?>) ((Map<?, ?>) posto.get("geometry")).get("coordinates");

            String nome = testo(dati, "name");
            String via = testo(dati, "street");
            String citta = Stream.of("city", "town", "village", "county")
                    .map(c -> testo(dati, c)).filter(Objects::nonNull).findFirst().orElse(null);
            boolean eUnaVia = "highway".equals(dati.get("osm_key"));
            if (via == null) {
                via = nome; // una via, una piazza, un parco: il nome fa da indirizzo
            } else if (testo(dati, "housenumber") != null) {
                via = via + " " + testo(dati, "housenumber");
            }
            String indirizzo = Stream.of(via, citta).filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new))
                    .stream().collect(Collectors.joining(", "));
            if (indirizzo.isBlank()) {
                continue;
            }
            var s = new Suggerimento(eUnaVia || nome == null ? "" : taglia(nome, 100), taglia(indirizzo, 200),
                    ((Number) punto.get(1)).doubleValue(), ((Number) punto.get(0)).doubleValue());
            trovati.putIfAbsent(s.nome() + "|" + s.indirizzo(), s);
        }
        return new ArrayList<>(trovati.values());
    }

    private static String testo(Map<?, ?> dati, String campo) {
        return dati.get(campo) instanceof String s && !s.isBlank() ? s : null;
    }

    private static String taglia(String s, int massimo) {
        return s.length() <= massimo ? s : s.substring(0, massimo);
    }
}
