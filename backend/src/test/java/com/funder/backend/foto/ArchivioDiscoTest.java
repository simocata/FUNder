package com.funder.backend.foto;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La cartella delle foto è la stessa, che il backend parta da FUNder/ o da backend/. */
class ArchivioDiscoTest {

    @TempDir Path progetto;

    @Test
    void dallaCartellaPrincipaleLeFotoFinisconoInBackend() throws IOException {
        Files.createDirectories(progetto.resolve("backend"));
        Files.createFile(progetto.resolve("backend/pom.xml"));

        assertThat(ArchivioDisco.trova(progetto, "media")).isEqualTo(progetto.resolve("backend/media"));
        assertThat(ArchivioDisco.trova(progetto.resolve("backend"), "media")).isEqualTo(progetto.resolve("backend/media"));
    }

    @Test
    void unPercorsoAssolutoRestaDovE() {
        assertThat(ArchivioDisco.trova(progetto, "/var/foto")).isEqualTo(Path.of("/var/foto"));
    }
}
