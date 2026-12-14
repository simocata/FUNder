package com.funder.backend.foto;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** L'archivio "disco locale": una cartella (funder.media.cartella). */
@Slf4j
@Component
public class ArchivioDisco implements ArchivioFile {

    private final Path base;

    public ArchivioDisco(@Value("${funder.media.cartella}") String cartella) {
        this.base = Path.of(cartella).toAbsolutePath().normalize();
    }

    public Path base() {
        return base;
    }

    @Override
    public void salva(String percorso, byte[] contenuto) {
        Path destinazione = risolvi(percorso);
        try {
            Files.createDirectories(destinazione.getParent());
            Files.write(destinazione, contenuto);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossibile salvare " + percorso, e);
        }
    }

    @Override
    public void cancella(String percorso) {
        try {
            Files.deleteIfExists(risolvi(percorso));
        } catch (IOException e) {
            // Un file rimasto sul disco non deve far fallire l'operazione: lo segnaliamo e basta
            log.warn("Non sono riuscito a cancellare il file {}", percorso, e);
        }
    }

    /** Il percorso finale deve stare dentro la cartella dei media (niente "../"). */
    private Path risolvi(String percorso) {
        Path risolto = base.resolve(percorso).normalize();
        if (!risolto.startsWith(base)) {
            throw new IllegalArgumentException("Percorso non valido: " + percorso);
        }
        return risolto;
    }
}
