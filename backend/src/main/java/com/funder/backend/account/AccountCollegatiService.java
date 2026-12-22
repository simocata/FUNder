package com.funder.backend.account;

import com.funder.backend.account.dto.MioAccountResponse;
import com.funder.backend.comune.ErroreApplicazione;
import com.funder.backend.sicurezza.GestoreSessione;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Il cambio account stile Instagram: nello stesso browser si fa login con più account
 * (es. il proprio e quello dell'associazione) e si passa dall'uno all'altro senza password.
 *
 * <p>Regole:
 * <ul>
 *   <li>si aggiunge un account solo facendo login con la sua password (o con il suo Google);</li>
 *   <li>al massimo {@value #MASSIMO} account per browser;</li>
 *   <li>l'elenco sta solo nella sessione di quel browser: nessuno sa che gli account sono collegati;</li>
 *   <li>un account cancellato, sospeso o che ha cambiato password sparisce dall'elenco.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class AccountCollegatiService {

    public static final int MASSIMO = 5;

    private final AccountRepository accountRepository;
    private final GestoreSessione gestoreSessione;
    private final JdbcClient db;

    /** Una riga del menu «Cambia account». */
    public record AccountCollegato(Long id, String username, String nome, String foto, boolean attivo,
                                   long avvisiNonLetti) {
    }

    /**
     * Da chiamare al posto di gestoreSessione.avvia dopo aver controllato password o Google.
     * Con aggiungi=false è un login normale: il browser dimentica gli altri account.
     */
    public void accedi(Account account, boolean aggiungi, HttpServletRequest richiesta, HttpServletResponse risposta) {
        Map<Long, Integer> collegati = aggiungi ? validi(richiesta) : new HashMap<>();
        if (!collegati.containsKey(account.getId()) && collegati.size() >= MASSIMO) {
            throw ErroreApplicazione.conflitto("TROPPI_ACCOUNT",
                    "Puoi collegare al massimo " + MASSIMO + " account. Esci da uno per aggiungerne un altro", null);
        }
        Map<Long, Integer> nuovi = new java.util.LinkedHashMap<>(collegati);
        nuovi.put(account.getId(), account.getVersioneSessione());
        gestoreSessione.avvia(account.getId(), account.permesso(), richiesta, risposta);
        gestoreSessione.salvaCollegati(richiesta, nuovi);
    }

    /** Il menu «Cambia account»: gli account validi, nell'ordine in cui sono stati aggiunti. */
    public List<AccountCollegato> elenco(HttpServletRequest richiesta) {
        Map<Long, Integer> collegati = validi(richiesta);
        gestoreSessione.salvaCollegati(richiesta, collegati); // dimentica quelli non più validi
        Map<Long, Account> account = accountRepository.findAllById(collegati.keySet()).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        Map<Long, Long> nonLetti = avvisiNonLetti(collegati.keySet());
        Long attivo = GestoreSessione.attivo();
        List<AccountCollegato> elenco = new ArrayList<>();
        for (Long id : collegati.keySet()) {
            Account a = account.get(id);
            elenco.add(new AccountCollegato(id, a.getUsername(), a.getNome(),
                    a.getFoto() == null ? null : "/media/" + a.getFoto(), id.equals(attivo),
                    nonLetti.getOrDefault(id, 0L)));
        }
        return elenco;
    }

    /** Passa a un altro account già collegato in questo browser. */
    public MioAccountResponse cambia(long accountId, HttpServletRequest richiesta, HttpServletResponse risposta) {
        Map<Long, Integer> collegati = validi(richiesta);
        if (!collegati.containsKey(accountId)) {
            gestoreSessione.salvaCollegati(richiesta, collegati);
            throw ErroreApplicazione.nonTrovato("ACCOUNT_NON_COLLEGATO",
                    "Questo account non è più collegato: accedi di nuovo con la sua password");
        }
        Account account = accountRepository.findById(accountId).orElseThrow();
        gestoreSessione.avvia(account.getId(), account.permesso(), richiesta, risposta);
        gestoreSessione.salvaCollegati(richiesta, collegati);
        return MioAccountResponse.da(account);
    }

    /**
     * «Esci da questo account»: se ne restano altri collegati si passa al primo (e lo si restituisce),
     * altrimenti è un logout normale.
     */
    public Optional<MioAccountResponse> esciDaQuesto(HttpServletRequest richiesta, HttpServletResponse risposta) {
        Map<Long, Integer> collegati = validi(richiesta);
        collegati.remove(GestoreSessione.attivo());
        if (collegati.isEmpty()) {
            gestoreSessione.chiudi(richiesta, risposta);
            return Optional.empty();
        }
        Account prossimo = accountRepository.findById(collegati.keySet().iterator().next()).orElseThrow();
        gestoreSessione.avvia(prossimo.getId(), prossimo.permesso(), richiesta, risposta);
        gestoreSessione.salvaCollegati(richiesta, collegati);
        return Optional.of(MioAccountResponse.da(prossimo));
    }

    /** Solo gli account che esistono ancora, non sono sospesi e non hanno chiuso le sessioni nel frattempo. */
    private Map<Long, Integer> validi(HttpServletRequest richiesta) {
        Map<Long, Integer> collegati = gestoreSessione.collegati(richiesta);
        if (collegati.isEmpty()) {
            return collegati;
        }
        Map<Long, Account> account = accountRepository.findAllById(collegati.keySet()).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        collegati.entrySet().removeIf(voce -> {
            Account a = account.get(voce.getKey());
            return a == null || a.isSospeso() || a.getVersioneSessione() != voce.getValue();
        });
        return collegati;
    }

    private Map<Long, Long> avvisiNonLetti(java.util.Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> conti = new HashMap<>();
        db.sql("select account_id, count(*) as quanti from notifica where account_id in (:ids) and not letta group by account_id")
                .param("ids", ids)
                .query((riga, n) -> Map.entry(riga.getLong("account_id"), riga.getLong("quanti")))
                .list()
                .forEach(voce -> conti.put(voce.getKey(), voce.getValue()));
        return conti;
    }
}
