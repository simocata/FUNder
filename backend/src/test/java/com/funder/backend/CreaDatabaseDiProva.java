package com.funder.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Prima di avviare l'app per i test, crea il database "funder_test" se non c'è ancora.
 * Le tabelle le prepara poi Flyway, come sempre. (È registrata in META-INF/spring.factories.)
 */
public class CreaDatabaseDiProva implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment ambiente, SpringApplication applicazione) {
        String indirizzo = ambiente.getProperty("spring.datasource.url", "");
        if (!indirizzo.endsWith("/funder_test")) {
            return;
        }
        String manutenzione = indirizzo.substring(0, indirizzo.lastIndexOf('/')) + "/postgres";
        try (Connection connessione = DriverManager.getConnection(manutenzione,
                ambiente.getProperty("spring.datasource.username"), ambiente.getProperty("spring.datasource.password"));
             Statement istruzione = connessione.createStatement();
             ResultSet esiste = istruzione.executeQuery("select 1 from pg_database where datname = 'funder_test'")) {
            if (!esiste.next()) {
                try (Statement crea = connessione.createStatement()) {
                    crea.execute("create database funder_test");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Non riesco a preparare il database di prova: Docker è acceso "
                    + "e c'è il file .env? (" + e.getMessage() + ")", e);
        }
    }
}
