import { del, get, post, put } from './client.js'

export const categorie = () => get('/api/categorie')

// filtri: { categorie: ['musica'], prezzoMax: 0, dal: Date, al: Date, q: 'jazz', lat, lng, raggioKm, pagina: 0 } (tutti facoltativi)
function parametriRicerca({ categorie: scelte = [], prezzoMax, dal, al, q, lat, lng, raggioKm } = {}) {
  const parametri = new URLSearchParams()
  if (scelte.length > 0) parametri.set('categorie', scelte.join(','))
  if (prezzoMax !== undefined && prezzoMax !== null && prezzoMax !== '') parametri.set('prezzoMax', String(prezzoMax))
  if (dal) parametri.set('dal', dal.toISOString())
  if (al) parametri.set('al', al.toISOString())
  if (q && q.trim()) parametri.set('q', q.trim())
  if (lat != null && lng != null) {
    parametri.set('lat', String(lat))
    parametri.set('lng', String(lng))
    if (raggioKm) parametri.set('raggioKm', String(raggioKm))
  }
  return parametri
}

export function cercaEventi({ pagina = 0, ...filtri } = {}) {
  const parametri = parametriRicerca(filtri)
  if (pagina > 0) parametri.set('pagina', String(pagina))
  const testo = parametri.toString()
  return get('/api/eventi' + (testo ? '?' + testo : ''))
}

// Per la vista a mappa: gli stessi filtri, ma tutti i puntini in una volta (id, titolo, luogo, inizio, prezzo, latitudine, longitudine)
export function eventiPerMappa(filtri = {}) {
  const testo = parametriRicerca(filtri).toString()
  return get('/api/eventi/mappa' + (testo ? '?' + testo : ''))
}

export const eventiSimili = (id) => get(`/api/eventi/${id}/simili`)

export const dettaglioEvento = (id) => get(`/api/eventi/${id}`)
export const mieiEventi = (pagina = 0) => get(`/api/me/eventi?pagina=${pagina}`)
// Pubblicare e modificare mandano una richiesta "multipart": una parte "evento" (JSON) e le foto (file).
function formEvento(dati, nuoveFoto, tieniFoto = []) {
  const form = new FormData()
  form.append('evento', new Blob([JSON.stringify(dati)], { type: 'application/json' }))
  nuoveFoto.forEach((file) => form.append('foto', file))
  tieniFoto.forEach((id) => form.append('tieniFoto', String(id)))
  return form
}

export const creaEvento = (dati, nuoveFoto) => post('/api/eventi', formEvento(dati, nuoveFoto))
export const modificaEvento = (id, dati, nuoveFoto, tieniFoto) =>
  put(`/api/eventi/${id}`, formEvento(dati, nuoveFoto, tieniFoto))
export const cancellaEvento = (id) => del(`/api/eventi/${id}`)

export const idPreferiti = () => get('/api/me/preferiti/id')
// quando: 'in-arrivo' oppure 'passati'
export const preferiti = (pagina = 0, quando = 'in-arrivo') => get(`/api/me/preferiti?pagina=${pagina}&quando=${quando}`)
export const mettiCuore = (id) => put(`/api/eventi/${id}/preferito`)
export const togliCuore = (id) => del(`/api/eventi/${id}/preferito`)
export const contaVisita = (id) => post(`/api/eventi/${id}/visita`)

// "Ci vado": le risposte alla domanda "chi viene?" (risposta: 'SI' | 'FORSE' | 'NO')
export const partecipazione = (id) => get(`/api/eventi/${id}/partecipazione`)
export const rispondi = (id, risposta) => put(`/api/eventi/${id}/partecipazione`, { risposta })
export const ritira = (id) => del(`/api/eventi/${id}/partecipazione`)

// Iscrizione dal sito, con posti e lista d'attesa
export const iscrizione = (id) => get(`/api/eventi/${id}/iscrizione`)
export const iscriviti = (id, persone) => put(`/api/eventi/${id}/iscrizione`, { persone })
export const disdici = (id) => del(`/api/eventi/${id}/iscrizione`)

// Le righe speciali della home
export const popolari = () => get('/api/eventi/popolari')
export const perTe = () => get('/api/me/per-te')

// Quante persone ci vanno e le facce di chi ha scelto di farsi vedere
export const chiCiVa = (id) => get(`/api/eventi/${id}/chi-ci-va`)
// Evento → fino a 3 persone che seguo e ci vanno (per le schede)
export const seguitiCiVanno = () => get('/api/me/seguiti-ci-vanno')
// "Avvisami se cambia": { attiva, iscritto }
export const campanellaEvento = (id) => get(`/api/eventi/${id}/campanella`)
export const accendiCampanellaEvento = (id) => put(`/api/eventi/${id}/campanella`)
export const spegniCampanellaEvento = (id) => del(`/api/eventi/${id}/campanella`)

// Per chi organizza: messaggio a iscritti e "Ci vado", check-in all'ingresso
export const messaggioAgliIscritti = (id, testo) => post(`/api/eventi/${id}/messaggio`, { testo })
export const segnaPresente = (id, username, presente) =>
  put(`/api/eventi/${id}/iscrizioni/${encodeURIComponent(username)}/presente`, { presente })

// Domande sotto l'evento
export const domande = (id) => get(`/api/eventi/${id}/domande`)
export const chiedi = (id, testo) => post(`/api/eventi/${id}/domande`, { testo })
export const rispondiDomanda = (id, domanda, testo) => put(`/api/eventi/${id}/domande/${domanda}/risposta`, { testo })
export const cancellaDomanda = (id, domanda) => del(`/api/eventi/${id}/domande/${domanda}`)

// «Com'è andata?»: voti da 1 a 5 dopo l'evento
export const recensioni = (id) => get(`/api/eventi/${id}/recensioni`)
export const vota = (id, voto, testo) => put(`/api/eventi/${id}/recensione`, { voto, testo })
export const togliVoto = (id) => del(`/api/eventi/${id}/recensione`)
