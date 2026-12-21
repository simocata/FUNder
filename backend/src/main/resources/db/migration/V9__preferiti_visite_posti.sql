-- Cuore (preferiti), numero di visite e accesso "aperto a tutti" o "a posti limitati"
ALTER TABLE evento
    ADD COLUMN posti_limitati BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN visite         BIGINT  NOT NULL DEFAULT 0;

CREATE TABLE preferito (
    account_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    evento_id  BIGINT      NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    creato_il  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, evento_id)
);

CREATE INDEX preferito_per_evento ON preferito (evento_id);
