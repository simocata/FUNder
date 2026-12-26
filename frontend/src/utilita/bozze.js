// La bozza di un evento nuovo resta in questo browser: chiudendo la pagina per sbaglio non si perde niente
// (le foto no: sono file, vanno riscelte). Ogni account ha la sua, così chi usa lo stesso computer non la vede.
const PREFISSO = 'funder:bozza-evento'
const chiave = (idAccount) => `${PREFISSO}:${idAccount}`

export function leggiBozza(idAccount) {
  try {
    localStorage.removeItem(PREFISSO) // la vecchia bozza senza proprietario: non si sa più di chi era
    const bozza = JSON.parse(localStorage.getItem(chiave(idAccount)))
    return bozza && typeof bozza === 'object' && bozza.titolo !== undefined ? bozza : null
  } catch {
    return null
  }
}

export function salvaBozza(idAccount, dati) {
  try {
    const qualcosa = dati.titolo || dati.descrizione || dati.luogo || dati.indirizzo || dati.inizio
    if (qualcosa) localStorage.setItem(chiave(idAccount), JSON.stringify(dati))
    else localStorage.removeItem(chiave(idAccount))
  } catch {
    // memoria del browser piena o bloccata: niente bozza
  }
}

export function cancellaBozza(idAccount) {
  try {
    localStorage.removeItem(chiave(idAccount))
  } catch {
    // niente
  }
}

// Uscendo da tutti gli account, sul computer non resta nessuna bozza
export function cancellaTutteLeBozze() {
  try {
    Object.keys(localStorage)
      .filter((k) => k.startsWith(PREFISSO))
      .forEach((k) => localStorage.removeItem(k))
  } catch {
    // niente
  }
}
