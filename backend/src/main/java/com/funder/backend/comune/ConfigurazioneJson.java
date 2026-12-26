package com.funder.backend.comune;

import com.fasterxml.jackson.core.StreamReadConstraints;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Quanto può essere lungo un singolo testo nelle richieste JSON. */
@Configuration
class ConfigurazioneJson {

    /** Il campo più lungo (il biglietto di Google) ha 4096 caratteri: oltre questo numero è solo un tentativo di rallentare il server. */
    static final int MAX_TESTO = 20_000;

    @Bean
    Jackson2ObjectMapperBuilderCustomizer limitiJson() {
        return costruttore -> costruttore.postConfigurer(json -> json.getFactory().setStreamReadConstraints(
                StreamReadConstraints.builder().maxStringLength(MAX_TESTO).build()));
    }
}
