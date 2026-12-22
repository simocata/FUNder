-- Organizzatori "verificati": la spunta la assegna l'admin
ALTER TABLE account ADD COLUMN verificato BOOLEAN NOT NULL DEFAULT FALSE;
