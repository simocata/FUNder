package com.funder.backend.comune;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Toglie dai testi ricevuti il "carattere zero" (invisibile): PostgreSQL non lo accetta
 * e nessuno lo scrive per davvero.
 */
@Configuration
class ConfigurazioneTesti {

    @Bean
    SimpleModule testiSenzaCarattereZero() {
        SimpleModule modulo = new SimpleModule("testi-senza-carattere-zero");
        modulo.addDeserializer(String.class, new StringDeserializer() {
            @Override
            public String deserialize(JsonParser lettore, DeserializationContext contesto) throws IOException {
                String testo = super.deserialize(lettore, contesto);
                return testo == null ? null : testo.replace("\u0000", "");
            }
        });
        return modulo;
    }
}
