import { get } from './client.js'

// I numeri dei propri eventi, negli ultimi N giorni
export const dashboard = (giorni) => get(`/api/me/dashboard?giorni=${giorni}`)
