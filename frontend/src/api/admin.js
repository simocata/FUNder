import { del, get, patch, post } from './client.js'

export const eventi = (pagina = 0) => get(`/api/admin/eventi?pagina=${pagina}`)
export const impostaVisibilita = (id, visibile) => patch(`/api/admin/eventi/${id}/visibilita`, { visibile })
export const cancellaEvento = (id) => del(`/api/admin/eventi/${id}`)

export const utenti = (q, pagina = 0) =>
  get(`/api/admin/utenti?pagina=${pagina}${q ? `&q=${encodeURIComponent(q)}` : ''}`)
export const sospendi = (id, sospeso) => patch(`/api/admin/utenti/${id}/sospensione`, { sospeso })

export const categorie = () => get('/api/admin/categorie')
export const creaCategoria = (nome) => post('/api/admin/categorie', { nome })
export const attivaCategoria = (id, attiva) => patch(`/api/admin/categorie/${id}`, { attiva })
