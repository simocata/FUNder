-- Le visite giorno per giorno, per i grafici della dashboard.
-- "finta" segna i dati di prova inseriti con dati-finti/aggiungi.sql, così si possono togliere.
CREATE TABLE visita_giorno (
    evento_id BIGINT  NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    giorno    DATE    NOT NULL,
    conteggio INTEGER NOT NULL,
    finta     BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (evento_id, giorno)
);

CREATE INDEX visita_giorno_per_data ON visita_giorno (giorno);
