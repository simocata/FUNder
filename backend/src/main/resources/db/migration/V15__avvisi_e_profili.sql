-- Avvisi (campanella + email), scelte di chi li riceve, copertina del profilo, check-in agli eventi.

-- Cosa ricevere per email (si cambia dalle Impostazioni). La campanella sul sito c'è sempre.
ALTER TABLE account
    ADD COLUMN avvisi_nuovi_eventi   BOOLEAN NOT NULL DEFAULT TRUE,  -- un profilo che segui pubblica un evento
    ADD COLUMN avvisi_promemoria     BOOLEAN NOT NULL DEFAULT TRUE,  -- il giorno prima degli eventi che ti interessano
    ADD COLUMN avvisi_riepilogo      BOOLEAN NOT NULL DEFAULT TRUE,  -- il giovedì: cosa c'è nel weekend
    ADD COLUMN mostra_partecipazioni BOOLEAN NOT NULL DEFAULT FALSE, -- la mia faccia tra "chi ci va" (solo se lo scelgo)
    ADD COLUMN copertina             VARCHAR(255);                   -- immagine grande in cima al profilo

-- Promemoria a chi ha messo il cuore o ha risposto "Ci vado" (quello per gli iscritti c'era già)
ALTER TABLE evento ADD COLUMN promemoria_interessati_il TIMESTAMPTZ;

-- Check-in: chi organizza spunta chi è arrivato davvero
ALTER TABLE iscrizione ADD COLUMN presente BOOLEAN NOT NULL DEFAULT FALSE;

-- La campanella: gli avvisi sul sito
CREATE TABLE notifica (
    id         BIGSERIAL    PRIMARY KEY,
    account_id BIGINT       NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    testo      VARCHAR(300) NOT NULL,
    link       VARCHAR(300),
    letta      BOOLEAN      NOT NULL DEFAULT FALSE,
    creato_il  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX notifica_per_account ON notifica (account_id, creato_il DESC);
