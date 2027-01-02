-- Chi cambia username lascia il vecchio nome qui. Per 90 giorni nessun altro lo può prendere, e i vecchi link
-- (anche quelli nei QR già stampati) portano al suo profilo finché il nome non diventa di qualcun altro.
CREATE TABLE username_lasciato (
    username    VARCHAR(30) PRIMARY KEY,
    account_id  BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    lasciato_il TIMESTAMPTZ NOT NULL
);

CREATE INDEX username_lasciato_per_account ON username_lasciato (account_id);
