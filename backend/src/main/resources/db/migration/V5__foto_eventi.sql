-- Le foto degli eventi: nel database c'è solo il percorso dei file (che stanno nella cartella media/).
CREATE TABLE foto (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id         BIGINT       NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    percorso          VARCHAR(255) NOT NULL,   -- versione grande, es. eventi/7f3a....jpg
    percorso_miniatura VARCHAR(255) NOT NULL,  -- versione piccola
    posizione         SMALLINT     NOT NULL,   -- 0 = la prima (quella di copertina)
    creato_il         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT foto_posizione_valida CHECK (posizione BETWEEN 0 AND 2),
    CONSTRAINT foto_posizione_unica UNIQUE (evento_id, posizione) DEFERRABLE INITIALLY DEFERRED
);
CREATE INDEX foto_per_evento ON foto (evento_id);
