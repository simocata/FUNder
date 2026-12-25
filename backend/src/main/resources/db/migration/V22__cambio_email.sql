-- «Cambia email» dalle impostazioni: il link arriva al nuovo indirizzo, e l'indirizzo cambia solo quando viene aperto.
-- Fino ad allora il nuovo indirizzo sta qui, insieme al codice del link.
ALTER TABLE token_email ADD COLUMN nuova_email VARCHAR(254);
ALTER TABLE token_email DROP CONSTRAINT token_email_tipo_valido;
ALTER TABLE token_email ADD CONSTRAINT token_email_tipo_valido
    CHECK (tipo IN ('VERIFICA', 'RESET_PASSWORD', 'CAMBIO_EMAIL'));
ALTER TABLE token_email ADD CONSTRAINT token_email_nuova_email
    CHECK ((tipo = 'CAMBIO_EMAIL') = (nuova_email IS NOT NULL));
