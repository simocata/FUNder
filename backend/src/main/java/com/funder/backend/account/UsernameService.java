package com.funder.backend.account;

import com.funder.backend.comune.ErroreApplicazione;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Di chi è uno username, e di chi era. Un nome lasciato resta bloccato per un po': altrimenti chi lo prende subito
 * riceverebbe le visite dei vecchi link e dei QR già stampati, e sembrerebbe la persona di prima.
 */
@Service
@RequiredArgsConstructor
public class UsernameService {

    /** Per quanto tempo un nome lasciato non lo può prendere nessun altro. */
    static final Duration BLOCCO = Duration.ofDays(90);
    /** Quante volte si può cambiare in 30 giorni: senza un limite, una persona sola bloccherebbe nomi a decine. */
    static final int CAMBI_MASSIMI = 3;
    static final Duration PERIODO_CAMBI = Duration.ofDays(30);

    private final JdbcClient db;
    private final Clock orologio;

    /** L'account che usa questo username; se non lo usa nessuno, l'ultimo che l'ha lasciato. */
    @Transactional(readOnly = true)
    public Optional<Long> diChiE(String username) {
        return db.sql("""
                        select id from (
                          select id, 1 as ordine from account where username = :nome
                          union all
                          select account_id, 2 from username_lasciato where username = :nome) trovati
                        order by ordine limit 1""")
                .param("nome", RegoleUsername.normalizza(username)).query(Long.class).optional();
    }

    /** Vero se questa persona non lo può prendere (chi: null se si sta ancora iscrivendo). Il proprio vecchio nome sì. */
    @Transactional(readOnly = true)
    public boolean occupato(String username, Long chi) {
        return db.sql("""
                        select exists (select 1 from account where username = :nome)
                            or exists (select 1 from username_lasciato
                                       where username = :nome and lasciato_il > :dal
                                         and account_id is distinct from cast(:chi as bigint))""")
                .param("nome", username).param("chi", chi)
                .param("dal", Timestamp.from(orologio.instant().minus(BLOCCO)))
                .query(Boolean.class).single();
    }

    /** Mette da parte il vecchio nome. Da chiamare nella stessa transazione che salva quello nuovo. */
    @Transactional
    public void lascia(long accountId, String vecchio, String nuovo) {
        // Non conta il nome che si riprende: tornare indietro si può sempre
        long cambi = db.sql("""
                        select count(*) from username_lasciato
                        where account_id = :io and lasciato_il > :dal and username not in (:vecchio, :nuovo)""")
                .param("io", accountId).param("vecchio", vecchio).param("nuovo", nuovo)
                .param("dal", Timestamp.from(orologio.instant().minus(PERIODO_CAMBI)))
                .query(Long.class).single();
        if (cambi >= CAMBI_MASSIMI) {
            throw ErroreApplicazione.conflitto("TROPPI_CAMBI_USERNAME",
                    "Hai già cambiato username " + CAMBI_MASSIMI + " volte nell'ultimo mese: riprova più avanti", "username");
        }
        db.sql("""
                        insert into username_lasciato (username, account_id, lasciato_il) values (?, ?, ?)
                        on conflict (username) do update
                        set account_id = excluded.account_id, lasciato_il = excluded.lasciato_il""")
                .params(vecchio, accountId, Timestamp.from(orologio.instant())).update();
    }
}
