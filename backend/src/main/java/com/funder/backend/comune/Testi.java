package com.funder.backend.comune;

import java.util.regex.Pattern;

/** Pulisce i testi scritti dalle persone da ciò che non si vede ma cambia come si leggono. */
public final class Testi {

    /**
     * Si tolgono sempre: i caratteri di controllo (ma non l'a capo e la tabulazione), gli spazi larghi zero, i segni che
     * girano il verso della scrittura (un titolo si leggerebbe al contrario) e le lettere vuote di altri alfabeti.
     */
    private static final Pattern INVISIBILI = Pattern.compile(
            "[\\p{Cc}&&[^\\n\\r\\t]]"
            + "|[\\x{AD}\\x{34F}\\x{61C}\\x{115F}\\x{1160}\\x{17B4}\\x{17B5}\\x{180B}-\\x{180F}\\x{200B}\\x{200C}\\x{200E}\\x{200F}"
            + "\\x{202A}-\\x{202E}\\x{2060}-\\x{206F}\\x{2800}\\x{3164}\\x{FEFF}\\x{FFA0}\\x{FFF0}-\\x{FFFB}]");

    /** La "colla" invisibile delle emoji composte: 👨‍👩‍👧 sono tre emoji incollate. */
    private static final int COLLA = 0x200D;
    /** 🏴 seguita da etichette invisibili diventa la bandiera dell'Inghilterra, della Scozia o del Galles. */
    private static final int BANDIERA = 0x1F3F4;

    /** Almeno una lettera, un numero, un segno o un simbolo: altrimenti il testo sembra vuoto. */
    private static final Pattern QUALCOSA_SI_VEDE = Pattern.compile("[\\p{L}\\p{N}\\p{P}\\p{S}]");

    /** Ogni tipo di spazio, a capo compresi. */
    private static final Pattern SPAZI = Pattern.compile("[\\s\\p{Z}]+");

    private Testi() {
    }

    /** Il testo senza caratteri invisibili; vuoto se non resta niente che si veda. */
    public static String pulisci(String testo) {
        String pulito = senzaColla(INVISIBILI.matcher(testo).replaceAll(""));
        return QUALCOSA_SI_VEDE.matcher(pulito).find() ? pulito : "";
    }

    /** Per titoli e nomi, che stanno su una riga: gli a capo e gli spazi doppi diventano uno spazio solo. */
    public static String suUnaRiga(String testo) {
        return testo == null ? null : SPAZI.matcher(testo).replaceAll(" ").strip();
    }

    /** La colla resta solo tra due emoji e le etichette solo dopo una bandiera: altrove nascondono qualcosa. */
    private static String senzaColla(String testo) {
        int[] segni = testo.codePoints().toArray(); // un'emoji per Java sono due caratteri: così è un segno solo
        StringBuilder risultato = new StringBuilder(testo.length());
        boolean bandiera = false;
        for (int i = 0; i < segni.length; i++) {
            boolean etichetta = segni[i] >= 0xE0000 && segni[i] <= 0xE007F;
            bandiera = segni[i] == BANDIERA || (bandiera && etichetta);
            boolean resta = segni[i] == COLLA
                    ? i > 0 && finisceUnEmoji(segni[i - 1]) && i < segni.length - 1 && Character.isExtendedPictographic(segni[i + 1])
                    : !etichetta || bandiera;
            if (resta) {
                risultato.appendCodePoint(segni[i]);
            }
        }
        return risultato.toString();
    }

    /** L'emoji stessa, il colore della pelle (🏽) o il segno che la fa diventare a colori. */
    private static boolean finisceUnEmoji(int segno) {
        return Character.isExtendedPictographic(segno) || Character.isEmojiModifier(segno) || segno == 0xFE0F;
    }
}
