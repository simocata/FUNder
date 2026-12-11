package com.funder.backend.comune;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * L'orologio dell'app. Lo usiamo al posto di "adesso" scritto direttamente nel codice,
 * così nei test si può fingere di essere in un altro giorno.
 */
@Configuration
public class ConfigurazioneOrologio {

    @Bean
    Clock orologio() {
        return Clock.system(ZoneId.of("Europe/Rome"));
    }
}
