package com.funder.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.http.MediaTypeFactory;

/** Le impostazioni che valgono solo online (application-prod.properties): in sviluppo nessuno si accorgerebbe di un errore. */
class ConfigurazioneOnlineTest {

    @Test
    void iFileDelSitoPartonoCompressi() throws Exception {
        String elenco = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-prod.properties"))
                .getProperty("server.compression.mime-types");
        for (String file : List.of("index.html", "sito.js", "sito.css", "icona.svg", "dati.json")) {
            String tipo = MediaTypeFactory.getMediaType(file).orElseThrow().toString();
            assertThat(List.of(elenco.split(","))).as(file).contains(tipo);
        }
    }
}
