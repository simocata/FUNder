import { del, get, patch, post, put } from './client.js'

export const profilo = (username) => get(`/api/profili/${encodeURIComponent(username)}`)
export const eventiDelProfilo = (username, pagina = 0) =>
  get(`/api/profili/${encodeURIComponent(username)}/eventi?pagina=${pagina}`)
export const segui = (username) => post(`/api/profili/${encodeURIComponent(username)}/segui`)
export const nonSeguire = (username) => del(`/api/profili/${encodeURIComponent(username)}/segui`)
// La campanella del profilo: accesa = un avviso a ogni suo nuovo evento (accenderla fa anche seguire)
export const accendiCampanella = (username) => put(`/api/profili/${encodeURIComponent(username)}/campanella`)
export const spegniCampanella = (username) => del(`/api/profili/${encodeURIComponent(username)}/campanella`)
export const eventiSeguiti = (pagina = 0) => get(`/api/eventi/seguiti?pagina=${pagina}`)

// Il mio profilo
export const modificaProfilo = (dati) => patch('/api/me/profilo', dati)
export const cambiaFoto = (file) => {
  const form = new FormData()
  form.append('foto', file)
  return put('/api/me/foto', form)
}
export const togliFoto = () => del('/api/me/foto')
export const eliminaAccount = (conferma) => del('/api/me', conferma)

export const seguaci = (username) => get(`/api/profili/${encodeURIComponent(username)}/seguaci`)
export const seguiti = (username) => get(`/api/profili/${encodeURIComponent(username)}/seguiti`)
export const eventiPassati = (username, pagina = 0) =>
  get(`/api/profili/${encodeURIComponent(username)}/passati?pagina=${pagina}`)

export const cambiaCopertina = (file) => {
  const form = new FormData()
  form.append('foto', file)
  return put('/api/me/copertina', form)
}
export const togliCopertina = () => del('/api/me/copertina')

// Scelte sugli avvisi email: { nuoviEventi, promemoria, riepilogo, mostraPartecipazioni } (solo quelle da cambiare)
export const cambiaAvvisi = (scelte) => patch('/api/me/avvisi', scelte)
export const recensioniProfilo = (username) => get(`/api/profili/${encodeURIComponent(username)}/recensioni`)
// Solo quelle rimaste sul profilo dopo che l'evento è stato cancellato (le altre si tolgono dall'evento)
export const togliRecensioneRimasta = (id) => del(`/api/recensioni/${id}`)
