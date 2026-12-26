package com.funder.backend.account;

import java.time.Duration;

/** I tipi di link usa e getta mandati per email, ognuno con la sua durata. */
public enum TipoToken {
    VERIFICA(Duration.ofHours(24)),
    RESET_PASSWORD(Duration.ofHours(1)),
    CAMBIO_EMAIL(Duration.ofHours(1));

    private final Duration durata;

    TipoToken(Duration durata) {
        this.durata = durata;
    }

    public Duration durata() {
        return durata;
    }
}
