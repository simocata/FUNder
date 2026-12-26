-- Una sola regola per dire quando un evento è finito: l'ora di fine, oppure 6 ore dopo l'inizio se manca.
-- La calcola il database (anche per gli eventi già presenti) e la usano tutte le ricerche.
-- Il giro da "UTC" serve solo perché PostgreSQL accetta qui conti che non dipendono dal fuso orario.
ALTER TABLE evento ADD COLUMN termine timestamptz NOT NULL
    GENERATED ALWAYS AS (coalesce(fine, (inizio AT TIME ZONE 'UTC' + interval '6 hours') AT TIME ZONE 'UTC')) STORED;

CREATE INDEX evento_per_termine ON evento (termine);
