-- Chi segue chi (molti a molti): ogni riga è "il seguace segue il seguito, dal ...".
CREATE TABLE segue (
    seguace_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    seguito_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    creato_il  TIMESTAMPTZ NOT NULL DEFAULT now(),

    PRIMARY KEY (seguace_id, seguito_id),
    CONSTRAINT segue_non_se_stessi CHECK (seguace_id <> seguito_id)
);

-- Per contare in fretta i seguaci di un profilo
CREATE INDEX segue_per_seguito ON segue (seguito_id);
