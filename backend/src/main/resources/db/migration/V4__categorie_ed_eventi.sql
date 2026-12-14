-- Categorie ed eventi. Le coordinate sono numeri normali (la ricerca per distanza arriverà col passo 5).

CREATE TABLE categoria (
    id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome   VARCHAR(40) NOT NULL,
    slug   VARCHAR(40) NOT NULL,           -- usato nei filtri dell'indirizzo, es. ?categorie=musica
    attiva BOOLEAN     NOT NULL DEFAULT TRUE,   -- le categorie non si cancellano: si disattivano

    CONSTRAINT categoria_nome_unico UNIQUE (nome),
    CONSTRAINT categoria_slug_unico UNIQUE (slug),
    CONSTRAINT categoria_slug_formato CHECK (slug ~ '^[a-z0-9-]{2,40}$')
);

INSERT INTO categoria (nome, slug) VALUES
    ('Mangiare', 'mangiare'),
    ('Bere', 'bere'),
    ('Musica', 'musica'),
    ('Sport', 'sport'),
    ('Cultura', 'cultura'),
    ('Arte', 'arte'),
    ('Famiglia', 'famiglia'),
    ('All''aperto', 'all-aperto'),
    ('Mercatini', 'mercatini'),
    ('Altro', 'altro');

CREATE TABLE evento (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizzatore_id BIGINT        NOT NULL REFERENCES account (id) ON DELETE CASCADE,

    titolo          VARCHAR(100)  NOT NULL,
    descrizione     VARCHAR(2000),
    inizio          TIMESTAMPTZ   NOT NULL,
    fine            TIMESTAMPTZ,                       -- facoltativa
    luogo           VARCHAR(100)  NOT NULL,            -- es. "Pub Da Mario"
    indirizzo       VARCHAR(200)  NOT NULL,            -- es. "Via Roma 12, Milano"
    latitudine      DOUBLE PRECISION NOT NULL,
    longitudine     DOUBLE PRECISION NOT NULL,
    prezzo          NUMERIC(6, 2) NOT NULL DEFAULT 0,  -- 0 = gratis
    link_esterno    VARCHAR(500),
    visibile        BOOLEAN       NOT NULL DEFAULT TRUE,   -- l'admin può nasconderlo
    dettagli_extra  JSONB,                             -- informazioni facoltative che cambiano da evento a evento

    creato_il       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    modificato_il   TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT evento_fine_dopo_inizio CHECK (fine IS NULL OR fine >= inizio),
    CONSTRAINT evento_prezzo_valido    CHECK (prezzo >= 0),
    CONSTRAINT evento_latitudine_valida  CHECK (latitudine BETWEEN -90 AND 90),
    CONSTRAINT evento_longitudine_valida CHECK (longitudine BETWEEN -180 AND 180)
);

CREATE INDEX evento_per_inizio       ON evento (inizio);
CREATE INDEX evento_per_organizzatore ON evento (organizzatore_id);

-- Ogni evento ha da 1 a 3 categorie (il limite lo controlla il service)
CREATE TABLE evento_categoria (
    evento_id    BIGINT NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    categoria_id BIGINT NOT NULL REFERENCES categoria (id),
    PRIMARY KEY (evento_id, categoria_id)
);
