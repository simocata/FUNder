import { del, get, patch, post, put } from './client.js'

export const profilo = (username) => get(`/api/profili/${encodeURIComponent(username)}`)
export const eventiDelProfilo = (username, pagina = 0) =>
  get(`/api/profili/${encodeURIComponent(username)}/eventi?pagina=${pagina}`)
export const segui = (username) => post(`/api/profili/${encodeURIComponent(username)}/segui`)
export const nonSeguire = (username) => del(`/api/profili/${encodeURIComponent(username)}/segui`)
export const eventiSeguiti = (pagina = 0) => get(`/api/eventi/seguiti?pagina=${pagina}`)

// Il mio profilo
export const modificaProfilo = (dati) => patch('/api/me/profilo', dati)
export const cambiaFoto = (file) => {
  const form = new FormData()
  form.append('foto', file)
  return put('/api/me/foto', form)
}
export const togliFoto = () => del('/api/me/foto')
export const eliminaAccount = (password) => del('/api/me', { password })
