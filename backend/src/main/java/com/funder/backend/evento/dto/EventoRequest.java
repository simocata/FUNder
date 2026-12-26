package com.funder.backend.evento.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Il "foglietto" per pubblicare o modificare un evento: solo questi campi possono entrare
 * (chi lo organizza e la visibilità non si possono scegliere da qui).
 * I controlli sulle date e sulle categorie li fa EventoService.
 */
public record EventoRequest(
        @NotBlank(message = "Scrivi il titolo")
        @Size(max = 100, message = "Il titolo può avere al massimo 100 caratteri")
        String titolo,

        @Size(max = 2000, message = "La descrizione può avere al massimo 2000 caratteri")
        String descrizione,

        @NotNull(message = "Scegli quando inizia")
        Instant inizio,

        Instant fine,

        @NotBlank(message = "Scrivi il nome del luogo")
        @Size(max = 100, message = "Il nome del luogo può avere al massimo 100 caratteri")
        String luogo,

        @NotBlank(message = "Scrivi l'indirizzo")
        @Size(max = 200, message = "L'indirizzo può avere al massimo 200 caratteri")
        String indirizzo,

        @NotNull(message = "Manca la posizione sulla mappa")
        @DecimalMin(value = "-90", message = "La latitudine non è valida")
        @DecimalMax(value = "90", message = "La latitudine non è valida")
        Double latitudine,

        @NotNull(message = "Manca la posizione sulla mappa")
        @DecimalMin(value = "-180", message = "La longitudine non è valida")
        @DecimalMax(value = "180", message = "La longitudine non è valida")
        Double longitudine,

        @NotNull(message = "Scrivi il prezzo (0 se è gratis)")
        @DecimalMin(value = "0", message = "Il prezzo non può essere negativo")
        @DecimalMax(value = "9999.99", message = "Il prezzo è troppo alto")
        @Digits(integer = 4, fraction = 2, message = "Il prezzo può avere al massimo due decimali")
        BigDecimal prezzo,

        @Size(max = 500, message = "Il link può avere al massimo 500 caratteri")
        String linkEsterno,

        @NotEmpty(message = "Scegli almeno una categoria")
        @Size(max = 3, message = "Puoi scegliere al massimo 3 categorie")
        List<@NotNull(message = "Categoria non valida") Long> categorie,

        Boolean postiLimitati, // non scritto = aperto a tutti

        Boolean chiediPartecipazione, // non scritto = niente sondaggio "Ci vado"

        Boolean iscrizione, // non scritto = niente iscrizione dal sito (e non insieme al sondaggio)

        @Min(value = 1, message = "I posti devono essere almeno 1")
        @Max(value = 5000, message = "I posti sono troppi")
        Integer postiMassimi, // solo con l'iscrizione; vuoto = posti illimitati

        @Min(value = 0, message = "Le ripetizioni non possono essere negative")
        @Max(value = 12, message = "Puoi ripetere l'evento al massimo 12 volte")
        Integer ripetizioni, // solo pubblicando: quante altre volte, una a settimana alla stessa ora

        Boolean togliIscritti) { // solo modificando: sì, togli l'iscrizione anche se qualcuno si è già iscritto

    /** Toglie gli spazi ai lati dei testi; un campo facoltativo vuoto vale "non scritto". */
    public EventoRequest {
        postiLimitati = Boolean.TRUE.equals(postiLimitati);
        chiediPartecipazione = Boolean.TRUE.equals(chiediPartecipazione);
        iscrizione = Boolean.TRUE.equals(iscrizione);
        ripetizioni = ripetizioni == null ? 0 : ripetizioni;
        togliIscritti = Boolean.TRUE.equals(togliIscritti);
        postiMassimi = iscrizione ? postiMassimi : null;
        titolo = titolo == null ? null : titolo.strip();
        luogo = luogo == null ? null : luogo.strip();
        indirizzo = indirizzo == null ? null : indirizzo.strip();
        descrizione = descrizione == null || descrizione.isBlank() ? null : descrizione.strip();
        linkEsterno = linkEsterno == null || linkEsterno.isBlank() ? null : linkEsterno.strip();
    }
}
