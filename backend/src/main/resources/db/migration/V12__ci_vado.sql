-- "Ci vado": chi organizza può chiedere chi viene; chi guarda risponde Ci vado, Forse o Non posso.
ALTER TABLE evento ADD COLUMN chiedi_partecipazione BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE partecipazione (
    account_id    BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    evento_id     BIGINT      NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    risposta      VARCHAR(5)  NOT NULL,
    aggiornato_il TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, evento_id),
    CONSTRAINT partecipazione_risposta_valida CHECK (risposta IN ('SI', 'FORSE', 'NO'))
);

CREATE INDEX partecipazione_per_evento ON partecipazione (evento_id, risposta);
