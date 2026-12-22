package com.funder.backend.evento;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * I filtri della ricerca, combinati tra loro. Tutti facoltativi.
 * (La ricerca per distanza è in EventoRicercaVicina: i filtri delle due vanno tenuti uguali.)
 */
final class EventoRicerca {

    /** Un evento senza ora di fine si considera "ancora in corso" per queste ore dopo l'inizio. */
    static final Duration DURATA_PRESUNTA = Duration.ofHours(6);

    private EventoRicerca() {
    }

    /**
     * @param categorie  slug delle categorie (basta che l'evento ne abbia una)
     * @param prezzoMax  prezzo massimo (0 = solo gratis)
     * @param dal        l'evento deve finire dopo questo momento
     * @param al         l'evento deve iniziare prima di questo momento
     * @param parola     già pronta per il "like" (vedi {@link #perLike}): titolo, luogo, indirizzo o descrizione la contengono
     */
    static Specification<Evento> visibiliERecenti(List<String> categorie, BigDecimal prezzoMax,
                                                  Instant dal, Instant al, String parola, Instant adesso) {
        return (evento, query, cb) -> {
            query.distinct(true); // con più categorie lo stesso evento non deve comparire due volte
            List<Predicate> filtri = new ArrayList<>();
            filtri.add(cb.isTrue(evento.get("visibile")));
            filtri.add(organizzatoreAttivo(evento, cb));
            filtri.add(finitoDopo(evento, cb, adesso));

            if (categorie != null && !categorie.isEmpty()) {
                filtri.add(evento.join("categorie").get("slug").in(categorie));
            }
            if (prezzoMax != null) {
                filtri.add(cb.lessThanOrEqualTo(evento.get("prezzo"), prezzoMax));
            }
            if (dal != null) {
                filtri.add(finitoDopo(evento, cb, dal));
            }
            if (al != null) {
                filtri.add(cb.lessThanOrEqualTo(evento.get("inizio"), al));
            }
            if (parola != null) {
                filtri.add(cb.or(
                        cb.like(cb.lower(evento.get("titolo")), parola, '\\'),
                        cb.like(cb.lower(evento.get("luogo")), parola, '\\'),
                        cb.like(cb.lower(evento.get("indirizzo")), parola, '\\'),
                        cb.like(cb.lower(cb.coalesce(evento.<String>get("descrizione"), "")), parola, '\\')));
            }
            return cb.and(filtri.toArray(Predicate[]::new));
        };
    }

    /** La parola cercata pronta per il "like": niente spazi ai lati, minuscola, con % e _ resi innocui. Vuota = nessun filtro (null). */
    static String perLike(String scritto) {
        if (scritto == null || scritto.isBlank()) {
            return null;
        }
        String pulita = scritto.strip().toLowerCase(java.util.Locale.ROOT);
        pulita = pulita.length() > 100 ? pulita.substring(0, 100) : pulita;
        return "%" + pulita.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /** Gli eventi in programma (visibili, non finiti) di certi organizzatori: profili e "dai profili che segui". */
    static Specification<Evento> inProgrammaDi(java.util.Collection<Long> organizzatori, Instant adesso) {
        return (evento, query, cb) -> cb.and(
                cb.isTrue(evento.get("visibile")),
                organizzatoreAttivo(evento, cb),
                finitoDopo(evento, cb, adesso),
                evento.get("organizzatore").get("id").in(organizzatori));
    }

    /** Gli eventi di un account sospeso non si vedono (tornano se l'account viene riattivato). */
    private static Predicate organizzatoreAttivo(jakarta.persistence.criteria.Root<Evento> evento,
                                                 jakarta.persistence.criteria.CriteriaBuilder cb) {
        return cb.isFalse(evento.get("organizzatore").get("sospeso"));
    }

    /** "Finisce dopo il momento X": con l'ora di fine si guarda quella, altrimenti inizio + durata presunta. */
    private static Predicate finitoDopo(jakarta.persistence.criteria.Root<Evento> evento,
                                        jakarta.persistence.criteria.CriteriaBuilder cb, Instant momento) {
        Predicate conFine = cb.and(cb.isNotNull(evento.get("fine")),
                cb.greaterThanOrEqualTo(evento.get("fine"), momento));
        Predicate senzaFine = cb.and(cb.isNull(evento.get("fine")),
                cb.greaterThanOrEqualTo(evento.get("inizio"), momento.minus(DURATA_PRESUNTA)));
        return cb.or(conFine, senzaFine);
    }
}
