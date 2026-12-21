package com.funder.backend.geocodifica;

import java.util.Optional;

/**
 * Dall'indirizzo (o dalla città) alle coordinate. Oggi lo fa Nominatim/OpenStreetMap
 * (GeocoderNominatim); per cambiare fornitore basta scrivere un'altra implementazione.
 */
public interface Geocoder {

    record Posizione(double latitudine, double longitudine, String nome) {
    }

    Optional<Posizione> cerca(String testo);

    /** Il contrario: in che città (o paese) si trovano queste coordinate. */
    Optional<String> citta(double latitudine, double longitudine);
}
