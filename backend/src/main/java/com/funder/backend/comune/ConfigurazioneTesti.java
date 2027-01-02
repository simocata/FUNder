package com.funder.backend.comune;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.util.Locale;

/**
 * Toglie dai testi ricevuti i caratteri che non si vedono (vedi {@link Testi}).
 * Le password restano come sono state scritte: cambiarle qui lascerebbe fuori chi ne ha già una.
 */
@Configuration
class ConfigurazioneTesti {

    @Bean
    SimpleModule testiSenzaCaratteriInvisibili() {
        SimpleModule modulo = new SimpleModule("testi-senza-caratteri-invisibili");
        modulo.addDeserializer(String.class, new StringDeserializer() {
            @Override
            public String deserialize(JsonParser lettore, DeserializationContext contesto) throws IOException {
                String campo = lettore.currentName();
                String testo = super.deserialize(lettore, contesto);
                if (testo == null) {
                    return null;
                }
                boolean password = campo != null && campo.toLowerCase(Locale.ROOT).contains("password");
                // Il "carattere zero" va tolto sempre: PostgreSQL non lo accetta
                return password ? testo.replace("\u0000", "") : Testi.pulisci(testo);
            }
        });
        return modulo;
    }
}
