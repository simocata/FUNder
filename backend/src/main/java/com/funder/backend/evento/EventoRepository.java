package com.funder.backend.evento;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface EventoRepository extends JpaRepository<Evento, Long>, JpaSpecificationExecutor<Evento> {

    /** Il dettaglio: l'evento con chi lo organizza, in una sola query. */
    @EntityGraph(attributePaths = "organizzatore")
    Optional<Evento> findWithOrganizzatoreById(Long id);

    /** Più eventi in una volta (per la ricerca per distanza), con chi li organizza. */
    @EntityGraph(attributePaths = "organizzatore")
    List<Evento> findByIdIn(Collection<Long> ids);

    /** I miei eventi, anche quelli nascosti, i più recenti prima. */
    @EntityGraph(attributePaths = "organizzatore")
    Page<Evento> findByOrganizzatoreIdOrderByInizioDesc(Long organizzatoreId, Pageable pagina);

    /** Gli eventi non ancora finiti di una persona (per il limite di eventi attivi). Senza fine: valgono dall'inizio. */
    @Query("""
            select count(e) from Evento e
            where e.organizzatore.id = :organizzatoreId
              and ((e.fine is not null and e.fine >= :adesso) or (e.fine is null and e.inizio >= :adesso))
            """)
    long contaAttivi(Long organizzatoreId, Instant adesso);

    // Specifica per le liste filtrate (vedi EventoRicerca) + grafo per non fare una query per ogni evento
    @Override
    @EntityGraph(attributePaths = "organizzatore")
    Page<Evento> findAll(org.springframework.data.jpa.domain.Specification<Evento> spec, Pageable pagina);
}
