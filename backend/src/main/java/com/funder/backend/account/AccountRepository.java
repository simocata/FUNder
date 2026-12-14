package com.funder.backend.account;

import java.util.Optional;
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

    boolean existsByUsername(String username);
}
