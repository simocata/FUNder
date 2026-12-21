-- Segnalazioni degli eventi e messaggi all'assistenza, da gestire nel pannello admin

CREATE TABLE segnalazione (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id  BIGINT       NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    account_id BIGINT       REFERENCES account (id) ON DELETE SET NULL,
    motivo     VARCHAR(40)  NOT NULL,
    dettagli   VARCHAR(1000),
    creata_il  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    risolta_il TIMESTAMPTZ
);

-- Una persona ha al massimo una segnalazione aperta per evento
CREATE UNIQUE INDEX segnalazione_aperta_unica ON segnalazione (evento_id, account_id) WHERE risolta_il IS NULL;

CREATE TABLE messaggio_assistenza (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email       VARCHAR(254)  NOT NULL,
    oggetto     VARCHAR(120)  NOT NULL,
    testo       VARCHAR(3000) NOT NULL,
    creato_il   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    risposta    VARCHAR(3000),
    risposto_il TIMESTAMPTZ
);
