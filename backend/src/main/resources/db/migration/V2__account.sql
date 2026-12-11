-- Gli account degli utenti e tutto quello che serve per entrare:
-- accessi esterni (Google) e codici usa e getta inviati per email.

CREATE TABLE account (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Dati privati: mai visibili in pubblico
    email                    VARCHAR(254) NOT NULL,          -- salvata sempre in minuscolo
    password_hash            VARCHAR(100),                   -- BCrypt; vuota per chi entra solo con Google
    data_nascita             DATE,                           -- vuota finché non si completa la registrazione (Google)

    -- Profilo pubblico
    username                 VARCHAR(30),                    -- vuoto finché non si completa la registrazione (Google)
    nome                     VARCHAR(100),
    foto                     VARCHAR(255),                   -- percorso del file, es. profili/7f3a....jpg
    bio                      VARCHAR(150),
    link                     VARCHAR(500),

    -- Stato dell'account
    ruolo                    VARCHAR(10)  NOT NULL DEFAULT 'UTENTE',
    email_verificata         BOOLEAN      NOT NULL DEFAULT FALSE,
    sospeso                  BOOLEAN      NOT NULL DEFAULT FALSE,
    registrazione_completata BOOLEAN      NOT NULL DEFAULT FALSE,
    termini_accettati_il     TIMESTAMPTZ,                    -- quando ha spuntato "Accetto termini e privacy"
    creato_il                TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT account_email_unica    UNIQUE (email),
    CONSTRAINT account_username_unico UNIQUE (username),
    CONSTRAINT account_email_minuscola CHECK (email = lower(email)),
    CONSTRAINT account_username_formato CHECK (username ~ '^[a-z0-9._]{3,30}$'),
    CONSTRAINT account_ruolo_valido   CHECK (ruolo IN ('UTENTE', 'ADMIN')),
    -- Una registrazione completata ha per forza username, data di nascita e termini accettati
    CONSTRAINT account_registrazione_completa CHECK (
        NOT registrazione_completata
        OR (username IS NOT NULL AND data_nascita IS NOT NULL AND termini_accettati_il IS NOT NULL)
    )
);

-- Accessi tramite un fornitore esterno (oggi solo Google, domani forse Apple)
CREATE TABLE accesso_esterno (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id     BIGINT       NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    fornitore      VARCHAR(20)  NOT NULL,
    codice_esterno VARCHAR(255) NOT NULL,                    -- il codice dell'utente presso il fornitore
    creato_il      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT accesso_esterno_fornitore_valido CHECK (fornitore IN ('GOOGLE')),
    CONSTRAINT accesso_esterno_unico UNIQUE (fornitore, codice_esterno)
);
CREATE INDEX accesso_esterno_account_idx ON accesso_esterno (account_id);

-- Codici usa e getta mandati per email (verifica dell'email, nuova password).
-- Nel database c'è solo l'impronta (hash SHA-256) del codice, non il codice vero:
-- anche chi leggesse questa tabella non potrebbe usare i link.
CREATE TABLE token_email (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id  BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    hash_token  VARCHAR(64) NOT NULL,
    tipo        VARCHAR(20) NOT NULL,
    scade_il    TIMESTAMPTZ NOT NULL,
    creato_il   TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT token_email_hash_unico UNIQUE (hash_token),
    CONSTRAINT token_email_tipo_valido CHECK (tipo IN ('VERIFICA', 'RESET_PASSWORD'))
);
CREATE INDEX token_email_account_idx ON token_email (account_id);
