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

    /** Gli eventi non ancora finiti di una persona (per il limite di eventi attivi). */
    @Query("""
            select count(e) from Evento e
            where e.organizzatore.id = :organizzatoreId
              and e.termine >= :adesso
            """)
    long contaAttivi(Long organizzatoreId, Instant adesso);

    /** Vero se questa persona ha già pubblicato lo stesso evento: titolo, luogo e una di queste date. */
    @Query("""
            select count(e) > 0 from Evento e
            where e.organizzatore.id = :organizzatoreId
              and lower(e.titolo) = lower(:titolo) and lower(e.luogo) = lower(:luogo) and e.inizio in :inizi
            """)
    boolean giàPubblicato(Long organizzatoreId, String titolo, String luogo, Collection<Instant> inizi);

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

    /** Gli eventi con il cuore che si possono ancora vedere e non sono ancora finiti: prima i più vicini. */
    @EntityGraph(attributePaths = "organizzatore")
    @Query("""
            select e from Evento e
            where e.id in :ids and e.visibile = true and e.organizzatore.sospeso = false
              and e.termine >= :adesso
            order by e.inizio, e.id
            """)
    Page<Evento> visibiliInArrivoTra(Collection<Long> ids, Instant adesso, Pageable pagina);

    /** Gli eventi con il cuore già finiti: prima i più recenti. */
    @EntityGraph(attributePaths = "organizzatore")
    @Query("""
            select e from Evento e
            where e.id in :ids and e.visibile = true and e.organizzatore.sospeso = false
              and e.termine < :adesso
            order by e.inizio desc, e.id desc
            """)
    Page<Evento> visibiliPassatiTra(Collection<Long> ids, Instant adesso, Pageable pagina);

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

    // ── Popolari e "Per te" (restituiscono solo gli id, nell'ordine giusto) ──

    /**
     * I più apprezzati tra adesso e "fino". Punteggio: 1 per ogni cuore, 2 per ogni "Ci vado", 1 per ogni persona
     * iscritta e 1 ogni 10 visite. Entrano solo gli eventi con almeno "minimo" punti: se nessuno li ha, la riga
     * resta vuota (meglio niente che i primi eventi in ordine di data spacciati per popolari).
     */
    @Query(value = """
            select id from (
              select e.id, e.inizio,
                     (select count(*) from preferito p where p.evento_id = e.id)
                     + 2 * (select count(*) from partecipazione p where p.evento_id = e.id and p.risposta = 'SI')
                     + (select coalesce(sum(i.persone), 0) from iscrizione i where i.evento_id = e.id and not i.in_attesa)
                     + e.visite / 10 as punti
              from evento e join account a on a.id = e.organizzatore_id
              where e.visibile and not a.sospeso and e.inizio > :adesso and e.inizio < :fino) t
            where punti >= :minimo
            order by punti desc, inizio
            limit :quanti
            """, nativeQuery = true)
    List<Long> idPopolari(Instant adesso, Instant fino, int minimo, int quanti);

    /**
     * "Per te": i prossimi eventi delle 3 categorie che una persona guarda di più (cuori, "Ci vado", iscrizioni),
     * esclusi i suoi e quelli che ha già salvato.
     */
    @Query(value = """
            with gusti as (
              select ec.categoria_id from evento_categoria ec
              where ec.evento_id in (select evento_id from preferito where account_id = :io
                                     union all select evento_id from partecipazione where account_id = :io and risposta in ('SI', 'FORSE')
                                     union all select evento_id from iscrizione where account_id = :io)
              group by ec.categoria_id order by count(*) desc limit 3)
            select e.id from evento e join account a on a.id = e.organizzatore_id
            where e.visibile and not a.sospeso and e.inizio > :adesso and e.organizzatore_id <> :io
              and e.id not in (select evento_id from preferito where account_id = :io)
              and exists (select 1 from evento_categoria ec where ec.evento_id = e.id and ec.categoria_id in (select categoria_id from gusti))
            order by e.inizio
            limit :quanti
            """, nativeQuery = true)
    List<Long> idPerTe(long io, Instant adesso, int quanti);

    /** Gli eventi già finiti di un organizzatore, i più recenti prima (per il profilo). */
    @EntityGraph(attributePaths = "organizzatore")
    @Query("""
            select e from Evento e
            where e.organizzatore.id = :organizzatoreId and e.visibile = true
              and e.termine < :adesso
            order by e.inizio desc
            """)
    Page<Evento> passatiDi(Long organizzatoreId, Instant adesso, Pageable pagina);
}
