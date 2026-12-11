package com.funder.backend.account;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TokenEmailRepository extends JpaRepository<TokenEmail, Long> {

    Optional<TokenEmail> findByHashTokenAndTipo(String hashToken, TipoToken tipo);

    /** Cancella i link ancora validi di quel tipo (quando se ne manda uno nuovo vale solo l'ultimo). */
    @Modifying
    @Query("delete from TokenEmail t where t.account = :account and t.tipo = :tipo")
    void cancellaTutti(Account account, TipoToken tipo);
}
