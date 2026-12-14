import { del, get, post, put } from './client.js'

export const categorie = () => get('/api/categorie')

// filtri: { categorie: ['musica'], prezzoMax: 0, dal: Date, al: Date, pagina: 0 } (tutti facoltativi)
export function cercaEventi({ categorie: scelte = [], prezzoMax, dal, al, pagina = 0 } = {}) {
  const parametri = new URLSearchParams()
  if (scelte.length > 0) parametri.set('categorie', scelte.join(','))
  if (prezzoMax !== undefined && prezzoMax !== null && prezzoMax !== '') parametri.set('prezzoMax', String(prezzoMax))
  if (dal) parametri.set('dal', dal.toISOString())
  if (al) parametri.set('al', al.toISOString())
  if (pagina > 0) parametri.set('pagina', String(pagina))
  const testo = parametri.toString()
  return get('/api/eventi' + (testo ? '?' + testo : ''))
}

export const dettaglioEvento = (id) => get(`/api/eventi/${id}`)
export const mieiEventi = (pagina = 0) => get(`/api/me/eventi?pagina=${pagina}`)
export const creaEvento = (dati) => post('/api/eventi', dati)
export const modificaEvento = (id, dati) => put(`/api/eventi/${id}`, dati)
export const cancellaEvento = (id) => del(`/api/eventi/${id}`)
