-- La posizione dell'evento come punto geografico, CALCOLATA da sola da latitudine e longitudine.
-- Serve solo alla ricerca per distanza (ST_DWithin / ST_Distance); nel codice Java restano i due numeri.
ALTER TABLE evento
    ADD COLUMN posizione geography(Point, 4326)
        GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitudine, latitudine), 4326)::geography) STORED;

CREATE INDEX evento_per_posizione ON evento USING GIST (posizione);
