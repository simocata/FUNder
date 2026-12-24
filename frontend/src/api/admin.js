import { del, get, patch, post } from './client.js'

export const eventi = (pagina = 0) => get(`/api/admin/eventi?pagina=${pagina}`)
export const impostaVisibilita = (id, visibile) => patch(`/api/admin/eventi/${id}/visibilita`, { visibile })
export const cancellaEvento = (id) => del(`/api/admin/eventi/${id}`)

export const utenti = (q, pagina = 0) =>
  get(`/api/admin/utenti?pagina=${pagina}${q ? `&q=${encodeURIComponent(q)}` : ''}`)
export const verifica = (id, verificato) => patch(`/api/admin/utenti/${id}/verificato`, { verificato })
export const sospendi = (id, sospeso) => patch(`/api/admin/utenti/${id}/sospensione`, { sospeso })

export const categorie = () => get('/api/admin/categorie')
export const creaCategoria = (nome) => post('/api/admin/categorie', { nome })
export const attivaCategoria = (id, attiva) => patch(`/api/admin/categorie/${id}`, { attiva })

export const riepilogo = () => get('/api/admin/riepilogo')
export const segnalazioni = () => get('/api/admin/segnalazioni')
export const risolviSegnalazione = (id) => post(`/api/admin/segnalazioni/${id}/risolta`)
export const togliContenuto = (id) => del(`/api/admin/segnalazioni/${id}/contenuto`)
export const messaggi = () => get('/api/admin/messaggi')
export const rispondi = (id, testo) => post(`/api/admin/messaggi/${id}/risposta`, { testo })
export const statistiche = (giorni) => get(`/api/admin/statistiche?giorni=${giorni}`)
