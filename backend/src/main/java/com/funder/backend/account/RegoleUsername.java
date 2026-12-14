package com.funder.backend.account;

import com.funder.backend.comune.ErroreApplicazione;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Le regole degli username, dall'analisi (sezione 2). */
public final class RegoleUsername {

    /** Da 3 a 30 caratteri: lettere minuscole, numeri, punto e trattino basso. */
    private static final Pattern FORMATO = Pattern.compile("^[a-z0-9._]{3,30}$");

    /** Nomi che nessuno può prendere (si possono aggiungere altri nomi qui). */
    private static final Set<String> RISERVATI = Set.of(
            "admin", "administrator", "amministratore", "root", "sistema", "system",
            "funder", "support", "supporto", "help", "aiuto", "info", "contatti", "staff",
            "moderatore", "moderator", "api", "media", "me", "null", "undefined",
            "privacy", "termini", "impostazioni", "accedi", "registrati", "eventi");

    private RegoleUsername() {
    }

    /** Lancia l'errore giusto se lo username (già normalizzato) non si può usare. */
    public static void controlla(String usernameNormalizzato) {
        if (!formatoValido(usernameNormalizzato)) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_NON_VALIDO",
                    "Lo username deve avere da 3 a 30 caratteri: lettere, numeri, punto e trattino basso",
                    "username");
        }
        if (riservato(usernameNormalizzato)) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_RISERVATO",
                    "Questo username non si può usare", "username");
        }
    }

    /** Toglie gli spazi ai lati e mette tutto in minuscolo: "SimoCata " diventa "simocata". */
    public static String normalizza(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    public static boolean formatoValido(String usernameNormalizzato) {
        return FORMATO.matcher(usernameNormalizzato).matches();
    }

    public static boolean riservato(String usernameNormalizzato) {
        return RISERVATI.contains(usernameNormalizzato);
    }
}
