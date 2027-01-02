package com.funder.backend.avvisi;

import static org.assertj.core.api.Assertions.assertThat;

import com.funder.backend.account.Account;
import com.funder.backend.account.AccountRepository;
import com.funder.backend.email.EmailDaInviare;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gli avvisi ravvicinati si riuniscono. Nei test l'attesa è di un minuto (application.properties): quindi al massimo
 * 3 minuti in tutto, e 6 tra un avviso e l'altro.
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@Transactional
class AvvisiInAttesaTest {

    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired AvvisiInAttesa inAttesa;
    @Autowired AvvisiService avvisi;
    @Autowired ApplicationEvents eventiRegistrati;

    Account circolo;
    Account anna;

    /** Anna segue il circolo, con la campanella accesa. */
    @BeforeEach
    void prepara() {
        circolo = account("circolo.at");
        anna = account("anna.at");
        jdbc.update("insert into segue (seguace_id, seguito_id, campanella) values (?, ?, true)", anna.getId(), circolo.getId());
    }

    private Account account(String username) {
        Account a = Account.nuovo(username + "@funder.test", "hash", username, LocalDate.of(1990, 1, 1));
        a.setEmailVerificata(true);
        return accountRepository.saveAndFlush(a);
    }

    private long evento(String titolo, String inizio) {
        return jdbc.queryForObject("""
                insert into evento (organizzatore_id, titolo, inizio, luogo, indirizzo, latitudine, longitudine, prezzo)
                values (?, ?, %s, 'Sala', 'Via Roma 1', 45.46, 9.19, 10) returning id""".formatted(inizio),
                Long.class, circolo.getId(), titolo);
    }

    private long pubblicato(String titolo) {
        long id = evento(titolo, "now() + interval '5 days'");
        inAttesa.nuovoEvento(id);
        return id;
    }

    /** Come se fosse passato del tempo. */
    private void passano(Duration tempo) {
        long s = tempo.toSeconds();
        jdbc.update("update evento set da_annunciare_dal = da_annunciare_dal - ? * interval '1 second', "
                + "cambiamento_avvisato_il = cambiamento_avvisato_il - ? * interval '1 second'", s, s);
        jdbc.update("update account set ultimo_annuncio_il = ultimo_annuncio_il - ? * interval '1 second'", s);
        jdbc.update("update evento_cambiato set primo_il = primo_il - ? * interval '1 second', "
                + "ultimo_il = ultimo_il - ? * interval '1 second'", s, s);
    }

    private List<String> avvisiDiAnna() {
        return jdbc.queryForList("select replace(testo, chr(160), ' ') from notifica where account_id = ? order by id",
                String.class, anna.getId());
    }

    private List<EmailDaInviare> email() {
        return eventiRegistrati.stream(EmailDaInviare.class).toList();
    }

    // ── Nuovi eventi ──

    @Test
    void treEventiDiFilaUnAvvisoSolo() {
        long primo = pubblicato("Concerto");
        pubblicato("Mercatino");
        pubblicato("Cineforum");
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty(); // si aspetta: magari ne arriva un altro

        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        inAttesa.manda();
        assertThat(avvisiDiAnna()).containsExactly("@circolo.at ha pubblicato 3 eventi: «Concerto», «Mercatino», «Cineforum»");
        assertThat(avvisi.campanella(anna.getId()).elenco().getFirst().link()).isEqualTo("/@circolo.at");
        assertThat(email()).hasSize(1);
        assertThat(email().getFirst().oggetto()).isEqualTo("3 nuovi eventi di @circolo.at");
        assertThat(email().getFirst().testo()).contains("Concerto", "Mercatino", "Cineforum", "/eventi/" + primo);
    }

    @Test
    void unEventoSoloPortaAllEvento() {
        long id = pubblicato("Concerto");
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).containsExactly("@circolo.at ha pubblicato «Concerto»");
        assertThat(avvisi.campanella(anna.getId()).elenco().getFirst().link()).isEqualTo("/eventi/" + id);
        assertThat(email().getFirst().oggetto()).isEqualTo("Nuovo evento: Concerto");
    }

    /** Prima bastava creare e cancellare lo stesso evento per mandare avvisi a raffica. */
    @Test
    void unEventoCancellatoSubitoNonSiAnnuncia() {
        for (int i = 0; i < 15; i++) {
            jdbc.update("delete from evento where id = ?", pubblicato("Prova " + i));
        }
        passano(Duration.ofMinutes(10));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();
    }

    @Test
    void dalloStessoProfiloPassaUnPoDiTempoTraDueAnnunci() {
        pubblicato("Primo");
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        pubblicato("Secondo");
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).hasSize(1);

        passano(Duration.ofMinutes(5));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).containsExactly("@circolo.at ha pubblicato «Primo»", "@circolo.at ha pubblicato «Secondo»");
    }

    @Test
    void chiPubblicaDiContinuoNonRimandaPerSempre() {
        for (int i = 0; i < 4; i++) {
            pubblicato("Evento " + i);
            passano(Duration.ofSeconds(50)); // mai un minuto intero di calma
        }
        inAttesa.manda();
        assertThat(avvisiDiAnna()).hasSize(1);
    }

    @Test
    void nascostiFinitiESospesiNonSiAnnunciano() {
        long nascosto = pubblicato("Nascosto");
        jdbc.update("update evento set visibile = false where id = ?", nascosto);
        long finito = evento("Finito", "now() - interval '2 days'");
        inAttesa.nuovoEvento(finito);
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();

        // Se l'admin lo mostra di nuovo, chi segue lo viene a sapere
        jdbc.update("update evento set visibile = true where id = ?", nascosto);
        jdbc.update("update account set sospeso = true where id = ?", circolo.getId());
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();
        jdbc.update("update account set sospeso = false where id = ?", circolo.getId());
        inAttesa.manda();
        assertThat(avvisiDiAnna()).containsExactly("@circolo.at ha pubblicato «Nascosto»");
    }

    // ── Modifiche ──

    private long conCuoreDiAnna(String inizio) {
        long id = evento("Cena", inizio);
        jdbc.update("insert into preferito (account_id, evento_id) values (?, ?)", anna.getId(), id);
        return id;
    }

    private void cambia(long id, String come) {
        inAttesa.staPerCambiare(id);
        jdbc.update("update evento set " + come + " where id = ?", id);
    }

    @Test
    void seiModificheDiFilaUnAvvisoSoloConLaDifferenza() {
        long id = conCuoreDiAnna("now() + interval '5 days'");
        for (int prezzo : new int[] {11, 12, 13, 14, 15}) {
            cambia(id, "prezzo = " + prezzo);
        }
        cambia(id, "luogo = 'Cortile'");
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();

        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        inAttesa.manda();
        assertThat(avvisiDiAnna()).containsExactly(
                "«Cena» è cambiato: ora è a Cortile (Via Roma 1), ora costa 15,00 € (prima 10,00 €)");
        assertThat(email()).hasSize(1);
    }

    @Test
    void seTornaComEraNonSiDiceNiente() {
        long id = conCuoreDiAnna("now() + interval '5 days'");
        cambia(id, "prezzo = 99");
        cambia(id, "prezzo = 10.00");
        cambia(id, "descrizione = 'Porta una sedia'");
        passano(Duration.ofMinutes(10));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from evento_cambiato where evento_id = ?", Long.class, id)).isZero();
    }

    @Test
    void traDueAvvisiDelloStessoEventoPassaUnPoDiTempo() {
        long id = conCuoreDiAnna("now() + interval '5 days'");
        cambia(id, "prezzo = 20");
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        cambia(id, "prezzo = 30");
        passano(Duration.ofSeconds(70));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).hasSize(1);
        passano(Duration.ofMinutes(5));
        inAttesa.manda();
        assertThat(avvisiDiAnna().getLast()).isEqualTo("«Cena» è cambiato: ora costa 30,00 € (prima 20,00 €)");
    }

    /** Chi ci va tra un'ora potrebbe essere già per strada. */
    @Test
    void seMancaPocoLAvvisoPartePrestoAncheDiNuovo() {
        long id = conCuoreDiAnna("now() + interval '1 hour'");
        for (String luogo : new String[] {"Cortile", "Palestra"}) {
            cambia(id, "luogo = '" + luogo + "'");
            inAttesa.manda();
            passano(Duration.ofSeconds(15));
            inAttesa.manda();
        }
        assertThat(avvisiDiAnna()).containsExactly("«Cena» è cambiato: ora è a Cortile (Via Roma 1)",
                "«Cena» è cambiato: ora è a Palestra (Via Roma 1)");
        // Era stasera e l'hanno spostato alla settimana prossima: è urgente lo stesso
        cambia(id, "inizio = now() + interval '7 days'");
        passano(Duration.ofSeconds(15));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).hasSize(3);
    }

    /** Chi legge conosce ancora la data di prima: è quella che deve riconoscere. */
    @Test
    void spostatoECancellatoSubitoSiDiceLaDataCheConosceva() {
        long id = conCuoreDiAnna("'2099-05-10T19:00:00Z'");
        cambia(id, "inizio = '2099-06-20T19:00:00Z'");
        avvisi.eventoCancellato(id);
        assertThat(avvisiDiAnna()).containsExactly("«Cena» di domenica 10 maggio alle 21:00 è stato cancellato");
    }

    @Test
    void aEventoFinitoNonSiDicePiuNiente() {
        long id = conCuoreDiAnna("now() + interval '1 hour'");
        cambia(id, "luogo = 'Cortile'");
        jdbc.update("update evento set inizio = now() - interval '1 day' where id = ?", id);
        passano(Duration.ofMinutes(10));
        inAttesa.manda();
        assertThat(avvisiDiAnna()).isEmpty();
    }
}
