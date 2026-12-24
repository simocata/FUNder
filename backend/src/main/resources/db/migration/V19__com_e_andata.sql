-- «Com'è andata?»: dopo l'evento chi c'era (iscritto o "Ci vado") lascia un voto da 1 a 5 e, se vuole, due righe.
-- Un voto per persona per evento (si può cambiare). Si vede sull'evento e sul profilo di chi organizza.
CREATE TABLE recensione (
    evento_id     BIGINT       NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    account_id    BIGINT       NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    voto          SMALLINT     NOT NULL CHECK (voto BETWEEN 1 AND 5),
    testo         VARCHAR(500),
    creata_il     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    modificata_il TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (evento_id, account_id)
);

CREATE INDEX recensione_per_account ON recensione (account_id);

-- Quando abbiamo chiesto «Com'è andata?» a chi c'era (una volta sola per evento)
ALTER TABLE evento ADD COLUMN com_e_andata_chiesto_il TIMESTAMPTZ;
