package com.funder.backend.account;

import com.funder.backend.comune.ErroreApplicazione;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Le regole degli username e del nome mostrato, dall'analisi (sezione 2). */
public final class RegoleUsername {

    /** Da 3 a 30 caratteri: lettere minuscole, numeri, punto e trattino basso. Non solo punti e trattini. */
    private static final Pattern FORMATO = Pattern.compile("^(?=.*[a-z0-9])[a-z0-9._]{3,30}$");

    /** Parole che usa il sito: nessuno può prenderle così come sono (si possono aggiungere altre parole qui). */
    private static final Set<String> DEL_SITO = Set.of(
            "info", "contatti", "api", "media", "me", "null", "undefined", "privacy", "termini", "impostazioni",
            "accedi", "registrati", "eventi");

    /** Chi gestisce FUNder. Nessuno può farsi passare per loro, nemmeno con punti, numeri o lettere che si somigliano. */
    private static final Set<String> CHI_GESTISCE = Set.of(
            "admin", "administrator", "amministratore", "amministrazione", "root", "sistema", "system", "staff",
            "support", "supporto", "help", "helpdesk", "aiuto", "assistenza", "assistenzaclienti", "servizioclienti",
            "moderatore", "moderatrice", "moderator", "moderazione", "sicurezza", "security", "ufficiale", "official",
            "webmaster", "postmaster", "noreply");

    /** Da sole non dicono niente, ma «Team Assistenza» o «Servizio Clienti» sì. */
    private static final Set<String> DI_CONTORNO = Set.of(
            "il", "la", "di", "del", "team", "servizio", "clienti", "centro", "account", "profilo", "tecnica", "tecnico",
            "online", "ore", "h");

    /** «funder» tutto attaccato (ma non «funderground»), oppure spezzato: «FUN der», «F.U.N.D.E.R». */
    private static final Pattern FUNDER = Pattern.compile("funder(?!ground)"
            + "|(?<![a-z])(fun[^a-z]+der|f[^a-z]+u[^a-z]+n[^a-z]+d[^a-z]+e[^a-z]+r)(?![a-z])");

    /** Numeri, simboli e lettere di altri alfabeti che si leggono come le nostre e, sotto, quella a cui somigliano. */
    private static final String SOSIA = "013457@$€ıłđøавеіѕјкмнорстухԁипгαβεηικμνορτυχλξᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘʀꜱᴛᴜᴠᴡʏᴢ";
    private static final String VERE = "oieastaseildoabeisjkmhopctyxdunrabenikmnoptuxaeabcdefghijklmnoprstuvwyz";

    private RegoleUsername() {
    }

    /**
     * Lancia l'errore giusto se lo username (già normalizzato) non si può usare.
     * gestore: chi lo chiede è un admin, e può chiamarsi come chi gestisce il sito (perché lo è).
     */
    public static void controlla(String usernameNormalizzato, boolean gestore) {
        if (!formatoValido(usernameNormalizzato)) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_NON_VALIDO",
                    "Lo username deve avere da 3 a 30 caratteri: lettere, numeri, punto e trattino basso (non solo punti e trattini)",
                    "username");
        }
        if (DEL_SITO.contains(usernameNormalizzato) || (!gestore && sembraChiGestisce(usernameNormalizzato))) {
            throw ErroreApplicazione.datiNonValidi("USERNAME_RISERVATO",
                    "Questo username non si può usare", "username");
        }
    }

    /** Il nome mostrato è libero, ma non deve far credere che dietro ci sia FUNder. */
    public static void controllaNome(String nome, boolean gestore) {
        if (nome != null && !gestore && sembraChiGestisce(nome)) {
            throw ErroreApplicazione.datiNonValidi("NOME_RISERVATO",
                    "Con questo nome sembreresti lo staff di FUNder: scegline un altro", "nome");
        }
    }

    /** Toglie gli spazi ai lati e mette tutto in minuscolo: "SimoCata " diventa "simocata". */
    public static String normalizza(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    public static boolean formatoValido(String usernameNormalizzato) {
        return FORMATO.matcher(usernameNormalizzato).matches();
    }

    /** Vero per «FUNder Assistenza», «Staff», «adm1n_2», «Team di supporto»; falso per «Assistenza anziani Milano». */
    public static boolean sembraChiGestisce(String testo) {
        // «É» diventa «e», e le lettere decorate (𝓕, Ⓕ, Ｆ) tornano normali
        String semplice = Normalizer.normalize(testo, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        if (FUNDER.matcher(senzaSosia(semplice)).find()) {
            return true;
        }
        // Spazi, punti ed emoji separano soltanto; «@staff» e «staff2» valgono come «staff»
        List<String> parole = Arrays.stream(semplice.split("[^\\p{L}\\p{N}@$€]+"))
                .map(parola -> senzaSosia(parola.replaceAll("^@|[0-9]+$", "")))
                .filter(parola -> !parola.isEmpty()).toList();
        return CHI_GESTISCE.contains(String.join("", parole))
                || (parole.stream().anyMatch(CHI_GESTISCE::contains)
                    && parole.stream().allMatch(parola -> CHI_GESTISCE.contains(parola) || DI_CONTORNO.contains(parola)));
    }

    private static String senzaSosia(String testo) {
        StringBuilder risultato = new StringBuilder(testo);
        for (int i = 0; i < risultato.length(); i++) {
            int dove = SOSIA.indexOf(risultato.charAt(i));
            if (dove >= 0) {
                risultato.setCharAt(i, VERE.charAt(dove));
            }
        }
        return risultato.toString();
    }
}
