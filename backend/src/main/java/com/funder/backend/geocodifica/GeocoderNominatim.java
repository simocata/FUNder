package com.funder.backend.geocodifica;

import com.funder.backend.comune.ErroreApplicazione;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Nominatim (OpenStreetMap). Regole d'uso rispettate qui, in un solo punto:
 * al massimo 1 richiesta al secondo, un User-Agent che dice chi siamo, risposte tenute in memoria
 * (la stessa ricerca non si ripete), niente suggerimenti mentre si scrive (lo decide il sito).
 */
@Slf4j
@Component
public class GeocoderNominatim implements Geocoder {

    private static final long PAUSA_MINIMA_MS = 1100;
    private static final int MAX_IN_MEMORIA = 500;

    private final RestClient client;
    private static final long ATTESA_MASSIMA_MS = 6000;
    private final ReentrantLock turno = new ReentrantLock(true);
    private long ultimaRichiesta;

    /** Le ultime ricerche (testo normalizzato → risultato, anche "non trovato"). */
    private final Map<String, Optional<Posizione>> memoria = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Optional<Posizione>> eldest) {
            return size() > MAX_IN_MEMORIA;
        }
    };

    public GeocoderNominatim(@Value("${funder.geocodifica.url}") String indirizzo,
                             @Value("${funder.geocodifica.user-agent}") String userAgent) {
        SimpleClientHttpRequestFactory fabbrica = new SimpleClientHttpRequestFactory();
        fabbrica.setConnectTimeout(3000);
        fabbrica.setReadTimeout(5000);
        this.client = RestClient.builder()
                .baseUrl(indirizzo)
                .requestFactory(fabbrica)
                .defaultHeader("User-Agent", userAgent)
                .defaultHeader("Accept-Language", "it")
                .build();
    }

    @Override
    public Optional<Posizione> cerca(String testo) {
        String chiave = testo.strip().toLowerCase(Locale.ROOT);
        Optional<Posizione> conosciuta = ricorda(chiave);
        if (conosciuta != null) {
            return conosciuta;
        }
        // Una richiesta alla volta verso Nominatim; chi trova la coda troppo lunga riceve subito un "riprova"
        try {
            if (!turno.tryLock(ATTESA_MASSIMA_MS, TimeUnit.MILLISECONDS)) {
                throw nonRisponde();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw nonRisponde();
        }
        try {
            conosciuta = ricorda(chiave); // qualcuno può averla cercata mentre aspettavamo
            if (conosciuta != null) {
                return conosciuta;
            }
            aspettaSeServe();
            try {
                List<Map<String, Object>> risposta = client.get()
                        .uri(u -> u.path("/search").queryParam("q", testo.strip()).queryParam("format", "jsonv2")
                                .queryParam("limit", 1).build())
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {
                        });
                Optional<Posizione> trovata = leggi(risposta);
                synchronized (memoria) {
                    memoria.put(chiave, trovata);
                }
                return trovata;
            } catch (RestClientException | IllegalArgumentException e) {
                log.warn("Nominatim non ha risposto: {}", e.toString());
                throw nonRisponde();
            } finally {
                ultimaRichiesta = System.currentTimeMillis();
            }
        } finally {
            turno.unlock();
        }
    }

    private Optional<Posizione> ricorda(String chiave) {
        synchronized (memoria) {
            return memoria.get(chiave);
        }
    }

    private static ErroreApplicazione nonRisponde() {
        return ErroreApplicazione.nonDisponibile("GEOCODIFICA_NON_DISPONIBILE",
                "Il servizio di ricerca dei luoghi non risponde: riprova tra poco");
    }

    private void aspettaSeServe() {
        long passato = System.currentTimeMillis() - ultimaRichiesta;
        if (passato < PAUSA_MINIMA_MS) {
            try {
                Thread.sleep(PAUSA_MINIMA_MS - passato);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static Optional<Posizione> leggi(List<Map<String, Object>> risposta) {
        if (risposta == null || risposta.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> primo = risposta.get(0);
        double lat = Double.parseDouble(String.valueOf(primo.get("lat")));
        double lon = Double.parseDouble(String.valueOf(primo.get("lon")));
        Object nome = primo.get("display_name");
        return Optional.of(new Posizione(lat, lon, nome == null ? "" : nome.toString()));
    }
}
