import { get } from './client.js'

// Da un indirizzo o una città alle coordinate: { latitudine, longitudine, nome }
export const cercaLuogo = (testo) => get(`/api/geocodifica?q=${encodeURIComponent(testo)}`)

// I luoghi proposti mentre si scrive: [{ nome, indirizzo, latitudine, longitudine }]
export const suggerisciLuoghi = (testo) => get(`/api/geocodifica/suggerimenti?q=${encodeURIComponent(testo)}`)
