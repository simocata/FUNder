package com.funder.backend.comune;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TestiTest {

    @Test
    void iCaratteriInvisibiliSpariscono() {
        assertThat(Testi.pulisci("Con\u200Bcer\u00ADto")).isEqualTo("Concerto");
        assertThat(Testi.pulisci("\u202Eotrecnoc\u202C")).isEqualTo("otrecnoc"); // prima si leggeva al contrario
        assertThat(Testi.pulisci("a\u0007b\u0000c")).isEqualTo("abc");
        assertThat(Testi.pulisci("a\u200Db")).isEqualTo("ab");
        assertThat(Testi.pulisci("Prima riga\n\tSeconda riga")).isEqualTo("Prima riga\n\tSeconda riga");
    }

    @Test
    void leEmojiRestanoIntere() {
        for (String emoji : new String[] {"👨‍👩‍👧", "🏳️‍🌈", "❤️", "👍🏽", "👩🏽‍🍳", "1️⃣", "🇮🇹", "❤️‍🔥", "🧑‍⚕️", "🙂‍↔️", "👁️‍🗨️", "👩‍🦰", "👩🏽‍❤️‍💋‍👨🏿",
                "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F"}) { // la bandiera inglese
            assertThat(Testi.pulisci("Festa " + emoji + " in piazza")).isEqualTo("Festa " + emoji + " in piazza");
        }
        // La stessa etichetta invisibile, senza una bandiera prima, è solo un modo per nascondere del testo
        assertThat(Testi.pulisci("Festa\uDB40\uDC67\uDB40\uDC62")).isEqualTo("Festa");
        assertThat(Testi.pulisci("👨\u200D")).isEqualTo("👨");
        assertThat(Testi.pulisci("👨\u200D\u200D👩")).isEqualTo("👨👩");
    }

    @Test
    void unTestoCheNonSiVedeEVuoto() {
        for (String vuoto : new String[] {"", "   ", "\u200B\u200B", "\u3164", "\u00A0\u2003", "\uFE0F", "\u2800"}) {
            assertThat(Testi.pulisci(vuoto)).isEmpty();
        }
    }

    @Test
    void iTitoliStannoSuUnaRiga() {
        assertThat(Testi.suUnaRiga("  Uno\n due\t\u00A0 tre \r\n")).isEqualTo("Uno due tre");
        assertThat(Testi.suUnaRiga(null)).isNull();
    }
}
