-- Cambio account stile Instagram: ogni browser si ricorda (nella sessione) gli account con cui ha fatto login.
-- Questo numero sale quando le sessioni di un account vengono chiuse (cambio password, sospensione...):
-- un account "ricordato" con il numero vecchio non si può più usare senza rifare il login.
alter table account add column versione_sessione integer not null default 0;
