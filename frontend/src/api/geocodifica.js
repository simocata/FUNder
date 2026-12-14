import { get } from './client.js'

// Da un indirizzo o una città alle coordinate: { latitudine, longitudine, nome }
export const cercaLuogo = (testo) => get(`/api/geocodifica?q=${encodeURIComponent(testo)}`)
