-- Iscrizione a un evento tramite il sito (senza pagamenti), con posti massimi e lista d'attesa.
-- Per ogni evento: niente, oppure il sondaggio "Ci vado" (chiedi_partecipazione), oppure l'iscrizione. Non entrambi.
ALTER TABLE evento
    ADD COLUMN iscrizioni_aperte     BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN posti_massimi         INTEGER,                    -- vuoto = posti illimitati
    ADD COLUMN promemoria_inviato_il TIMESTAMPTZ,
    ADD CONSTRAINT evento_sondaggio_o_iscrizione CHECK (NOT (iscrizioni_aperte AND chiedi_partecipazione)),
    ADD CONSTRAINT evento_posti_validi CHECK (posti_massimi IS NULL OR (iscrizioni_aperte AND posti_massimi BETWEEN 1 AND 5000));

CREATE TABLE iscrizione (
    account_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    evento_id  BIGINT      NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    persone    SMALLINT    NOT NULL DEFAULT 1,   -- quante persone comprende l'iscrizione (con eventuali bambini)
    in_attesa  BOOLEAN     NOT NULL DEFAULT FALSE,
    creato_il  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, evento_id),
    CONSTRAINT iscrizione_persone_valide CHECK (persone BETWEEN 1 AND 10)
);

CREATE INDEX iscrizione_per_evento ON iscrizione (evento_id, in_attesa, creato_il);
