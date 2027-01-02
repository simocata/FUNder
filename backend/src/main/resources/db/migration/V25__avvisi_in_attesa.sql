-- Gli avvisi non partono più uno per uno: aspettano qualche minuto e si riuniscono (vedi AvvisiInAttesa).

-- Nuovi eventi: da quando l'evento aspetta di essere annunciato a chi segue il profilo (vuoto = niente da annunciare),
-- e quando è partito l'ultimo annuncio di quel profilo.
ALTER TABLE evento ADD COLUMN da_annunciare_dal TIMESTAMPTZ;
ALTER TABLE account ADD COLUMN ultimo_annuncio_il TIMESTAMPTZ;
CREATE INDEX evento_da_annunciare ON evento (organizzatore_id) WHERE da_annunciare_dal IS NOT NULL;

-- Modifiche: com'era l'evento prima della prima modifica non ancora raccontata. L'avviso dice la differenza con adesso.
CREATE TABLE evento_cambiato (
    evento_id BIGINT        PRIMARY KEY REFERENCES evento (id) ON DELETE CASCADE,
    inizio    TIMESTAMPTZ   NOT NULL,
    luogo     VARCHAR(100)  NOT NULL,
    indirizzo VARCHAR(200)  NOT NULL,
    prezzo    NUMERIC(6, 2) NOT NULL,
    primo_il  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    ultimo_il TIMESTAMPTZ   NOT NULL DEFAULT now()
);
ALTER TABLE evento ADD COLUMN cambiamento_avvisato_il TIMESTAMPTZ;
