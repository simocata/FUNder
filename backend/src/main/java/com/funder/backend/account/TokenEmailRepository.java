package com.funder.backend.account;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TokenEmailRepository extends JpaRepository<TokenEmail, Long> {

    Optional<TokenEmail> findByHashTokenAndTipo(String hashToken, TipoToken tipo);

    Optional<TokenEmail> findFirstByAccountAndTipoOrderByCreatoIlDesc(Account account, TipoToken tipo);

    /**
     * Cancella UN link e dice quante righe ha cancellato: 0 vuol dire che un'altra richiesta
     * (doppio clic, anteprima del programma di posta) lo ha già usato un attimo prima.
     */
    @Modifying
    @Query("delete from TokenEmail t where t.id = :id")
    int cancellaPerId(Long id);

    /** Cancella i link ancora validi di quel tipo (quando se ne manda uno nuovo vale solo l'ultimo). */
    @Modifying
    @Query("delete from TokenEmail t where t.account = :account and t.tipo = :tipo")
    void cancellaTutti(Account account, TipoToken tipo);

    @Modifying
    @Query("delete from TokenEmail t where t.scadeIl < :adesso")
    int cancellaScaduti(Instant adesso);
}
