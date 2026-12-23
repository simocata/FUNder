-- La campanella si sceglie: per ogni profilo seguito e per ogni evento.

-- Profili: seguire mette i suoi eventi in "Dai profili che segui"; con la campanella accesa arriva anche
-- un avviso a ogni nuovo evento. Chi seguiva già un profilo la trova accesa (prima l'avviso arrivava a tutti).
ALTER TABLE segue ADD COLUMN campanella BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE segue SET campanella = TRUE;

-- Eventi: "Avvisami se cambia". Una riga solo quando la persona tocca la campanella.
-- Senza riga vale la regola di base: accesa per chi ha messo il cuore o ha detto "Ci vado"/"Forse".
-- Gli iscritti ricevono comunque gli avvisi sui cambiamenti (devono saperlo).
CREATE TABLE campanella_evento (
    account_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    evento_id  BIGINT      NOT NULL REFERENCES evento (id) ON DELETE CASCADE,
    attiva     BOOLEAN     NOT NULL,
    cambiata_il TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, evento_id)
);

CREATE INDEX campanella_evento_per_evento ON campanella_evento (evento_id) WHERE attiva;
