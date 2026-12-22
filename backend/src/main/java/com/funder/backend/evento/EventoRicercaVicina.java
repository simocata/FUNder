package com.funder.backend.evento;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * La ricerca "vicino a me": l'unica query che usa PostGIS.
 * ST_DWithin = "entro X metri" (usa l'indice), ST_Distance = "a quanti metri" (per l'ordine).
 * Gli altri filtri sono gli stessi di EventoRicerca (visibili, non finiti, categorie, prezzo, date).
 */
@Component
@RequiredArgsConstructor
class EventoRicercaVicina {

    record Trovato(long id, double distanzaMetri) {
    }

    record Risultato(List<Trovato> trovati, long totale) {
    }

    private static final String PUNTO = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";

    private static final String DOVE = """
            WHERE e.visibile
              AND EXISTS (SELECT 1 FROM account a WHERE a.id = e.organizzatore_id AND NOT a.sospeso)
              AND ST_DWithin(e.posizione, %s, :raggioMetri)
              AND (CASE WHEN e.fine IS NOT NULL THEN e.fine >= :adesso ELSE e.inizio >= :adessoMenoDurata END)
              AND (CAST(:prezzoMax AS numeric) IS NULL OR e.prezzo <= CAST(:prezzoMax AS numeric))
              AND (CAST(:dal AS timestamptz) IS NULL
                   OR CASE WHEN e.fine IS NOT NULL THEN e.fine >= CAST(:dal AS timestamptz)
                           ELSE e.inizio >= CAST(:dalMenoDurata AS timestamptz) END)
              AND (CAST(:al AS timestamptz) IS NULL OR e.inizio <= CAST(:al AS timestamptz))
              AND (CAST(:parola AS text) IS NULL
                   OR lower(e.titolo) LIKE CAST(:parola AS text) ESCAPE '\\'
                   OR lower(e.luogo) LIKE CAST(:parola AS text) ESCAPE '\\'
                   OR lower(e.indirizzo) LIKE CAST(:parola AS text) ESCAPE '\\'
                   OR lower(coalesce(e.descrizione, '')) LIKE CAST(:parola AS text) ESCAPE '\\')
              AND (:senzaCategorie OR EXISTS (
                     SELECT 1 FROM evento_categoria ec JOIN categoria c ON c.id = ec.categoria_id
                     WHERE ec.evento_id = e.id AND c.slug IN (:categorie)))
            """.formatted(PUNTO);

    private final NamedParameterJdbcTemplate jdbc;

    Risultato cerca(List<String> categorie, BigDecimal prezzoMax, Instant dal, Instant al, String parola, Instant adesso,
                    double lat, double lng, double raggioKm, int pagina, int dimensione) {
        boolean senzaCategorie = categorie == null || categorie.isEmpty();
        var parametri = new MapSqlParameterSource()
                .addValue("lat", lat)
                .addValue("lng", lng)
                .addValue("raggioMetri", raggioKm * 1000)
                .addValue("adesso", data(adesso))
                .addValue("adessoMenoDurata", data(adesso.minus(EventoRicerca.DURATA_PRESUNTA)))
                .addValue("prezzoMax", prezzoMax, Types.NUMERIC)
                .addValue("dal", data(dal), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("dalMenoDurata", dal == null ? null : data(dal.minus(EventoRicerca.DURATA_PRESUNTA)),
                        Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("al", data(al), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("parola", parola, Types.VARCHAR)
                .addValue("senzaCategorie", senzaCategorie)
                .addValue("categorie", senzaCategorie ? List.of("-") : categorie)
                .addValue("limite", dimensione)
                .addValue("saltare", (long) pagina * dimensione);

        Long totale = jdbc.queryForObject("SELECT count(*) FROM evento e " + DOVE, parametri, Long.class);
        List<Trovato> trovati = jdbc.query("""
                SELECT e.id, ST_Distance(e.posizione, %s) AS distanza
                FROM evento e
                """.formatted(PUNTO) + DOVE + """
                ORDER BY distanza ASC, e.inizio ASC, e.id ASC
                LIMIT :limite OFFSET :saltare
                """, parametri, (rs, n) -> new Trovato(rs.getLong("id"), rs.getDouble("distanza")));
        return new Risultato(trovati, totale == null ? 0 : totale);
    }

    private static OffsetDateTime data(Instant istante) {
        return istante == null ? null : OffsetDateTime.ofInstant(istante, ZoneOffset.UTC);
    }
}
