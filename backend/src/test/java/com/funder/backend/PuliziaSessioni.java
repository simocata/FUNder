package com.funder.backend;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Cancella le sessioni create durante un test.
 *
 * <p>Il timbro CSRF finto dei test (csrf()) salva una sessione nel database, e il database
 * la scrive fuori dalla "prova annullata". Senza questa pulizia le sessioni di prova
 * si accumulerebbero nel database di sviluppo.
 */
public class PuliziaSessioni implements BeforeEachCallback, AfterEachCallback {

    private static final ExtensionContext.Namespace NS = ExtensionContext.Namespace.create(PuliziaSessioni.class);

    @Override
    public void beforeEach(ExtensionContext contesto) {
        contesto.getStore(NS).put("inizio", System.currentTimeMillis());
    }

    @Override
    public void afterEach(ExtensionContext contesto) {
        long inizio = contesto.getStore(NS).get("inizio", Long.class);
        DataSource db = SpringExtension.getApplicationContext(contesto).getBean(DataSource.class);
        // Connessione a parte (non quella del test): così la cancellazione non viene "annullata" con il test
        try (Connection connessione = db.getConnection();
             PreparedStatement istruzione = connessione.prepareStatement(
                     "delete from spring_session where creation_time >= ?")) {
            istruzione.setLong(1, inizio);
            istruzione.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Pulizia delle sessioni di prova non riuscita", e);
        }
    }
}
