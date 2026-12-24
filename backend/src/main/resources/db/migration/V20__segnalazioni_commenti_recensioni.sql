-- Si possono segnalare anche i commenti e le recensioni sotto un evento.
-- La segnalazione resta legata all'evento; in più dice quale commento (domanda_id) o di chi è la recensione
-- (recensione_di). Se il commento o la recensione spariscono, sparisce anche la segnalazione.
ALTER TABLE segnalazione ADD COLUMN domanda_id BIGINT REFERENCES domanda (id) ON DELETE CASCADE;
ALTER TABLE segnalazione ADD COLUMN recensione_di BIGINT;
ALTER TABLE segnalazione ADD CONSTRAINT segnalazione_recensione
    FOREIGN KEY (evento_id, recensione_di) REFERENCES recensione (evento_id, account_id) ON DELETE CASCADE;
ALTER TABLE segnalazione ADD CONSTRAINT segnalazione_una_cosa
    CHECK (domanda_id IS NULL OR recensione_di IS NULL);

-- Una persona ha al massimo una segnalazione aperta per ogni cosa (l'evento, un commento, una recensione)
DROP INDEX segnalazione_aperta_unica;
CREATE UNIQUE INDEX segnalazione_aperta_unica
    ON segnalazione (evento_id, account_id, coalesce(domanda_id, 0), coalesce(recensione_di, 0))
    WHERE risolta_il IS NULL;
