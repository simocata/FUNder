package com.funder.backend.geocodifica;

import java.util.List;

/**
 * I luoghi proposti mentre si scrive, nel modulo dell'evento e nel campo «Dove» della home. Oggi li dà Photon (SuggeritorePhoton):
 * Nominatim, che usiamo per cercare un indirizzo preciso, vieta di usarlo per questo.
 */
public interface Suggeritore {

    /** {@code nome} è il nome del posto (un locale, una piazza); è vuoto per le vie e i numeri civici. */
    record Suggerimento(String nome, String indirizzo, double latitudine, double longitudine) {
    }

    List<Suggerimento> suggerisci(String testo);
}
