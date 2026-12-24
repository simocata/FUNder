-- Domande sotto un evento ("C'è parcheggio?"): le fa chi è interessato, risponde chi organizza.
-- Tutti vedono domande e risposte. Se l'evento o l'account spariscono, spariscono anche le domande.
CREATE TABLE domanda (
    id          BIGSERIAL PRIMARY KEY,
    evento_id   BIGINT        NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    account_id  BIGINT        NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    testo       VARCHAR(300)  NOT NULL,
    creata_il   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    risposta    VARCHAR(1000),
    risposta_il TIMESTAMPTZ
);

CREATE INDEX domanda_per_evento ON domanda (evento_id, creata_il DESC);
CREATE INDEX domanda_per_account ON domanda (account_id);
