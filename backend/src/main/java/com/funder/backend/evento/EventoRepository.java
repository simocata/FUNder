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
import org.springframework.data.jpa.repository.Modifying;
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

    // ── Preferiti (cuore) e visite ──

    @Modifying
    @Query(value = "insert into preferito (account_id, evento_id) values (:accountId, :eventoId) on conflict do nothing",
            nativeQuery = true)
    void metti(long accountId, long eventoId);

    @Modifying
    @Query(value = "delete from preferito where account_id = :accountId and evento_id = :eventoId", nativeQuery = true)
    void togli(long accountId, long eventoId);

    @Query(value = "select evento_id from preferito where account_id = :accountId", nativeQuery = true)
    List<Long> preferitiDi(long accountId);

    /** Gli eventi con il cuore che si possono ancora vedere, per data. */
    @EntityGraph(attributePaths = "organizzatore")
    @Query("""
            select e from Evento e
            where e.id in :ids and e.visibile = true and e.organizzatore.sospeso = false
            order by e.inizio, e.id
            """)
    Page<Evento> visibiliTra(Collection<Long> ids, Pageable pagina);

    @Modifying
    @Query("update Evento e set e.visite = e.visite + 1 where e.id = :id and e.visibile = true")
    int contaVisita(long id);

    /** La stessa visita nel conto del giorno (ora italiana), per i grafici dell'admin. */
    @Modifying
    @Query(value = """
            insert into visita_giorno (evento_id, giorno, conteggio)
            values (:eventoId, (now() at time zone 'Europe/Rome')::date, 1)
            on conflict (evento_id, giorno) do update set conteggio = visita_giorno.conteggio + 1
            """, nativeQuery = true)
    void contaVisitaDiOggi(long eventoId);
}
