// Le etichette che fanno capire al volo un evento: "Esaurito", "Ultimi 3 posti", "Nuovo", "Molto richiesto".
// Al massimo due, le più importanti prima.

const ORE_NUOVO = 48
const SOGLIA_ULTIMI_POSTI = 5
const RICHIESTO_CUORI = 35
const RICHIESTO_CI_VANNO = 15

export function etichetteEvento(evento, adesso = new Date()) {
  const etichette = []
  if (evento.iscrizioniAperte && evento.postiMassimi != null) {
    const rimasti = evento.postiMassimi - (evento.postiOccupati ?? 0)
    if (rimasti <= 0) etichette.push({ testo: 'Esaurito', tipo: 'esaurito' })
    else if (rimasti <= SOGLIA_ULTIMI_POSTI)
      etichette.push({ testo: rimasti === 1 ? 'Ultimo posto' : `Ultimi ${rimasti} posti`, tipo: 'urgente' })
  }
  if ((evento.cuori ?? 0) >= RICHIESTO_CUORI || (evento.ciVanno ?? 0) >= RICHIESTO_CI_VANNO) {
    etichette.push({ testo: 'Molto richiesto', tipo: 'richiesto' })
  }
  if (evento.creatoIl && adesso - new Date(evento.creatoIl) < ORE_NUOVO * 3600_000) {
    etichette.push({ testo: 'Nuovo', tipo: 'nuovo' })
  }
  return etichette.slice(0, 2)
}
