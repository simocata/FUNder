import { get, post } from './client.js'

// La campanella: { nonLette, elenco: [{ id, testo, link, letta, creatoIl }] }
export const campanella = () => get('/api/me/notifiche')
export const segnaLette = () => post('/api/me/notifiche/lette')
