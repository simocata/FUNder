package com.funder.backend.sicurezza;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/**
 * Il "banco accoglienza": dà il gettone (la sessione) a chi ha fatto login e lo ritira al logout.
 *
 * <p>Il nome dell'utente nella sessione è l'ID dell'account: così si possono chiudere tutte le
 * sessioni di un account (cambio password, sospensione, eliminazione) cercando per quel nome
 * nella tabella spring_session.
 */
@Component
@RequiredArgsConstructor
public class GestoreSessione {

    /** Il registro dei gettoni nel database (Spring Session JDBC), consultabile per nome utente. */
    private final FindByIndexNameSessionRepository<? extends Session> registro;

    private final JdbcClient db;

    private final SecurityContextRepository repository = new HttpSessionSecurityContextRepository();

    /** Nella sessione: gli account con cui questo browser ha fatto login (id → versione_sessione), in ordine. */
    static final String ACCOUNT_COLLEGATI = "funder.accountCollegati";

    /** Da chiamare DOPO aver controllato la password. */
    public void avvia(long accountId, String ruolo, HttpServletRequest richiesta, HttpServletResponse risposta) {
        // Se c'era già una sessione (anche di un altro), cambia il gettone: protegge dal "session fixation"
        if (richiesta.getSession(false) != null) {
            richiesta.changeSessionId();
        }
        SecurityContext contesto = SecurityContextHolder.createEmptyContext();
        contesto.setAuthentication(autenticazione(accountId, ruolo));
        SecurityContextHolder.setContext(contesto);
        repository.saveContext(contesto, richiesta, risposta);
    }

    /** Chi sei (id dell'account) e cosa puoi fare (ruolo), nel formato di Spring Security. */
    static Authentication autenticazione(long accountId, String ruolo) {
        UserDetails utente = User.withUsername(String.valueOf(accountId))
                .password("")
                .authorities("ROLE_" + ruolo)
                .build();
        return UsernamePasswordAuthenticationToken.authenticated(utente, null, utente.getAuthorities());
    }

    /** Logout: la sessione viene cancellata anche dal database. */
    public void chiudi(HttpServletRequest richiesta, HttpServletResponse risposta) {
        SecurityContextHolder.clearContext();
        HttpSession sessione = richiesta.getSession(false);
        if (sessione != null) {
            sessione.invalidate();
        }
    }

    /**
     * Chiude TUTTE le sessioni di un account, su qualsiasi dispositivo
     * (cambio password, sospensione, eliminazione dell'account).
     * Fa salire anche la versione_sessione: nei browser dove l'account era solo "ricordato"
     * (cambio account), non ci si potrà più passare senza rifare il login.
     */
    public void chiudiTutte(long accountId) {
        db.sql("update account set versione_sessione = versione_sessione + 1 where id = ?")
                .param(accountId).update();
        registro.findByPrincipalName(String.valueOf(accountId)).keySet().forEach(registro::deleteById);
    }

    /**
     * Come {@link #chiudiTutte}, ma chi ha appena cambiato la password dalle impostazioni resta dentro
     * (solo in questo browser). Va chiamato dopo il salvataggio.
     */
    public void chiudiAltre(long accountId, HttpServletRequest richiesta) {
        HttpSession questa = richiesta.getSession(false);
        Map<Long, Integer> collegati = collegati(richiesta);
        int versione = db.sql("update account set versione_sessione = versione_sessione + 1 where id = ? returning versione_sessione")
                .param(accountId).query(Integer.class).single();
        registro.findByPrincipalName(String.valueOf(accountId)).keySet().stream()
                .filter(id -> questa == null || !id.equals(questa.getId()))
                .forEach(registro::deleteById);
        if (questa != null) {
            collegati.put(accountId, versione);
            salvaCollegati(richiesta, collegati);
        }
    }

    /**
     * Gli account ricordati da questa sessione (id → versione_sessione), compreso quello attivo.
     * Vuoto se nessuno ha fatto login. Le sessioni nate prima del cambio account non hanno l'elenco:
     * c'è solo l'account attivo, che è valido (lo controlla ControlloSessione a ogni richiesta).
     */
    public Map<Long, Integer> collegati(HttpServletRequest richiesta) {
        Map<Long, Integer> collegati = new LinkedHashMap<>();
        HttpSession sessione = richiesta.getSession(false);
        if (sessione != null && sessione.getAttribute(ACCOUNT_COLLEGATI) instanceof Map<?, ?> salvati) {
            salvati.forEach((id, versione) -> collegati.put((Long) id, (Integer) versione));
        }
        Long attivo = attivo();
        if (attivo != null && !collegati.containsKey(attivo)) {
            db.sql("select versione_sessione from account where id = ?").param(attivo)
                    .query(Integer.class).optional()
                    .ifPresent(versione -> collegati.put(attivo, versione));
        }
        return collegati;
    }

    /** Salva l'elenco degli account ricordati (la sessione deve esistere: si chiama dopo avvia). */
    public void salvaCollegati(HttpServletRequest richiesta, Map<Long, Integer> collegati) {
        richiesta.getSession().setAttribute(ACCOUNT_COLLEGATI, new LinkedHashMap<>(collegati));
    }

    /** L'id dell'account attivo in questa richiesta, o null se non c'è login. */
    public static Long attivo() {
        Authentication autenticazione = SecurityContextHolder.getContext().getAuthentication();
        if (autenticazione == null || !autenticazione.isAuthenticated()) {
            return null;
        }
        try {
            return Long.parseLong(autenticazione.getName());
        } catch (NumberFormatException e) {
            return null; // anonimo
        }
    }
}
