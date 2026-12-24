// Le chiavi delle richieste di recensioni e commenti di un evento: le usano sia le schede sia i loro titoli
// (con il numero), così la richiesta parte una volta sola.
export const chiaveRecensioni = (idEvento, utente) => ['recensioni', idEvento, utente?.username ?? null]
export const chiaveCommenti = (idEvento, utente) => ['domande', idEvento, utente?.username ?? null]
