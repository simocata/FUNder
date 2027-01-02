package com.funder.backend.account;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Il "magazziniere" degli account: legge e scrive nella tabella account.
 * Spring scrive da solo il codice SQL a partire dal nome dei metodi.
 * Email e username vanno passati già in minuscolo.
 */
public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByEmail(String email);

    Optional<Account> findByUsername(String username);

    boolean existsByEmail(String email);

    /** Ferma le altre richieste della stessa persona fino alla fine di questa (chi segue, commenta o si iscrive non aspetta). */
    @Query(value = "select id from account where id = :id for no key update", nativeQuery = true)
    Long blocca(@Param("id") long id);

    /** Ricerca dell'admin: il testo (già minuscolo, con % _ \\ protetti) può stare in username, nome o email. */
    @Query("""
            select a from Account a
            where lower(coalesce(a.username, '')) like concat('%', :testo, '%') escape '\\'
               or lower(coalesce(a.nome, '')) like concat('%', :testo, '%') escape '\\'
               or lower(a.email) like concat('%', :testo, '%') escape '\\'
            """)
    Page<Account> cerca(@Param("testo") String testo, Pageable pageable);
}
