package com.funder.backend.account;

import java.util.Locale;
import java.util.Set;

/**
 * Le password che chi vuole rubare un account prova per prime. Non sono un elenco completo: insieme ai limiti
 * sui tentativi bastano a rendere inutile provarle a caso.
 */
final class PasswordFacili {

    /** Parole da rifiutare da sole o con numeri e simboli attorno ("password", "Password123!", "12juventus"). */
    private static final Set<String> PAROLE = Set.of(
            "password", "passw", "pass", "passwd", "parola", "segreto", "segreta", "cambiami", "prova", "provaprova",
            "test", "testtest", "utente", "user", "admin", "administrator", "amministratore", "root", "guest", "login",
            "funder", "funderit", "benvenuto", "benvenuta", "welcome", "letmein", "changeme", "default", "secret",
            "qwerty", "qwertyu", "qwertyui", "qwertyuiop", "qwertz", "qwe", "qwer", "asd", "asdf", "asdfgh", "asdfghjk",
            "asdfghjkl", "zxc", "zxcvbn", "zxcvbnm", "qazwsx", "qazwsxedc", "qweasd", "qweasdzxc", "abc", "abcd",
            "abcdef", "abcdefg", "abcdefgh", "abcdefghi", "abcabc", "ciao", "ciaociao", "ciaoatutti", "amore",
            "amoremio", "tiamo", "tiamotanto", "tesoro", "stella", "stellina", "principessa", "cucciolo", "bambina",
            "iloveyou", "loveyou", "iloveu", "love", "sunshine", "princess", "football", "baseball", "superman",
            "batman", "spiderman", "pokemon", "naruto", "monkey", "dragon", "master", "shadow", "killer", "computer",
            "internet", "samsung", "iphone", "google", "facebook", "instagram", "trustno", "whatever", "starwars",
            "juventus", "forzajuve", "juve", "milan", "forzamilan", "acmilan", "inter", "forzainter", "internazionale",
            "napoli", "forzanapoli", "roma", "forzaroma", "asroma", "lazio", "sslazio", "torino", "fiorentina",
            "atalanta", "bologna", "genoa", "sampdoria", "cagliari", "palermo", "milano", "italia", "italy", "ferrari",
            "ducati", "vespa", "calcio", "pizza", "estate", "inverno", "primavera", "gennaio", "dicembre",
            "francesco", "francesca", "alessandro", "alessandra", "andrea", "matteo", "lorenzo", "leonardo", "gabriele",
            "riccardo", "giuseppe", "giovanni", "antonio", "antonella", "salvatore", "vincenzo", "stefano", "stefania",
            "federico", "federica", "valentina", "valentino", "martina", "chiara", "giulia", "sofia", "aurora", "alice",
            "simone", "simona", "davide", "marco", "luca", "roberto", "roberta", "michele", "michela", "daniele",
            "daniela", "filippo", "emanuele", "nicola", "elisa", "sara", "laura", "paola", "anna", "maria", "mario",
            "charlie", "michael", "jordan", "daniel", "jessica", "ashley", "michelle", "nicole", "thomas", "jennifer");

    private PasswordFacili() {
    }

    /** Vero se si indovina in pochi tentativi. username ed email possono mancare (es. quando si reimposta la password). */
    static boolean facile(String password, String username, String email) {
        String p = password.toLowerCase(Locale.ROOT).strip();
        if (p.chars().noneMatch(Character::isLetter) && p.chars().allMatch(c -> c < 128 && Character.isDigit(c))) {
            return true; // solo numeri: sequenze, date di nascita, telefoni
        }
        if (p.chars().distinct().count() <= 2) {
            return true; // "aaaaaaaa", "abababab"
        }
        String parola = p.replaceAll("^[^\\p{L}]+|[^\\p{L}]+$", "");
        if (parola.isEmpty()) {
            return false;
        }
        // Le sostituzioni che conoscono tutti: "p4ssw0rd"
        String senzaTrucchi = parola.replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a')
                .replace('5', 's').replace('$', 's').replace('@', 'a');
        if (PAROLE.contains(parola) || PAROLE.contains(senzaTrucchi)) {
            return true;
        }
        return uguale(p, parola, username) || uguale(p, parola, email)
                || (email != null && uguale(p, parola, email.substring(0, Math.max(0, email.indexOf('@')))));
    }

    private static boolean uguale(String password, String parola, String dato) {
        return dato != null && !dato.isEmpty() && (password.equals(dato) || parola.equals(dato));
    }
}
