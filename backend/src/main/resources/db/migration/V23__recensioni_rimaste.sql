-- Chi organizza può cancellare un evento già finito, ma le recensioni non spariscono con lui: passano qui, restano
-- sul suo profilo e contano ancora nella media. L'evento invece se ne va davvero (foto, commenti, iscritti).
-- Il titolo si copia, perché l'evento non c'è più.
CREATE TABLE recensione_rimasta (
    id               BIGSERIAL PRIMARY KEY,
    organizzatore_id BIGINT       NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    account_id       BIGINT       NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    titolo_evento    VARCHAR(100) NOT NULL,
    voto             SMALLINT     NOT NULL CHECK (voto BETWEEN 1 AND 5),
    testo            VARCHAR(500),
    creata_il        TIMESTAMPTZ  NOT NULL,
    modificata_il    TIMESTAMPTZ  NOT NULL
);

CREATE INDEX recensione_rimasta_per_organizzatore ON recensione_rimasta (organizzatore_id);
CREATE INDEX recensione_rimasta_per_account ON recensione_rimasta (account_id);
