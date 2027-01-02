package com.funder.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.funder.backend.comune.ErroreApplicazione;
import org.junit.jupiter.api.Test;

/** Nessuno deve poter passare per chi gestisce FUNder, ma i nomi normali non vanno disturbati. */
class RegoleUsernameTest {

    @Test
    void iNomiCheSembranoLoStaffNonVannoBene() {
        for (String nome : new String[] {"FUNder", "FUNder Assistenza", "Assistenza FUNder", "AssistenzaFunder", "FUNderApp",
                "F.U.N.D.E.R", "FUN der", "FUN-der Milano", "FÙNDÉR", "FUND3R", "ＦＵＮＤＥＲ", "𝐅𝐔𝐍𝐝𝐞𝐫", "ꜰᴜɴᴅᴇʀ",
                "FUNd\u0435r", // con una «e» russa
                "Assistenza", "ASSISTENZA CLIENTI", "Team Assistenza", "Servizio clienti", "✅ Staff ✅", "Adm1n", "@admin",
                "Admin 2", "$taff", "Supp0rto", "Il moderatore", "Profilo ufficiale"}) {
            assertThat(RegoleUsername.sembraChiGestisce(nome)).as(nome).isTrue();
        }
    }

    @Test
    void iNomiNormaliVannoBene() {
        for (String nome : new String[] {"Mario Rossi", "Pro Loco di Milano", "Assistenza anziani Milano", "House of Underground",
                "FUNderground", "Girone F Under 17", "Best of Under 30", "Fun Derby", "Vasco Rossi Official", "Sistema bibliotecario",
                "Team Milano", "Il Circolo", "Amministrazione comunale", "42", "🎸", "Клуб"}) {
            assertThat(RegoleUsername.sembraChiGestisce(nome)).as(nome).isFalse();
        }
    }

    @Test
    void gliUsernameRiservati() {
        for (String username : new String[] {"admin", "funder", "funder.assistenza", "ilfunder", "f.u.n.d.e.r", "assistenza",
                "assistenza_1", "adm1n", "team_assistenza", "eventi", "me."}) {
            if (username.equals("me.")) { // le parole del sito sono vietate solo così come sono
                assertThatCode(() -> RegoleUsername.controlla(username, false)).doesNotThrowAnyException();
                continue;
            }
            assertThatThrownBy(() -> RegoleUsername.controlla(username, false)).as(username)
                    .isInstanceOf(ErroreApplicazione.class).hasMessage("Questo username non si può usare");
        }
        for (String username : new String[] {"mario.rossi", "houseofunderground", "best_of_under_30", "info.milano", "eventi.milano", "a_1"}) {
            assertThatCode(() -> RegoleUsername.controlla(username, false)).as(username).doesNotThrowAnyException();
        }
        // Chi gestisce il sito davvero può chiamarsi come vuole
        assertThatCode(() -> RegoleUsername.controlla("funder", true)).doesNotThrowAnyException();
        assertThatCode(() -> RegoleUsername.controllaNome("FUNder Assistenza", true)).doesNotThrowAnyException();
    }

    @Test
    void servonoAlmenoUnaLetteraOUnNumero() {
        for (String username : new String[] {"...", "___", "._.", "ab", "x".repeat(31), "mario rossi"}) {
            assertThat(RegoleUsername.formatoValido(username)).as(username).isFalse();
        }
        for (String username : new String[] {"abc", "..a", "123", "x".repeat(30)}) {
            assertThat(RegoleUsername.formatoValido(username)).as(username).isTrue();
        }
    }
}
