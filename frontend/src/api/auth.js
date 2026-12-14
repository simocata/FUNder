import { ErroreApi, get, post } from './client.js'

// Chi sono? Restituisce l'utente loggato, oppure null se nessuno ha fatto login.
export async function chiSono() {
  try {
    return await get('/api/me')
  } catch (errore) {
    if (errore instanceof ErroreApi && errore.stato === 401) return null
    throw errore
  }
}

export const registrati = (dati) => post('/api/auth/registrazione', dati)
export const accedi = (identificativo, password) => post('/api/auth/login', { identificativo, password })
export const esci = () => post('/api/auth/logout')
export const usernameDisponibile = (username) =>
  get('/api/auth/username-disponibile?username=' + encodeURIComponent(username))
export const reinviaVerifica = () => post('/api/me/reinvia-verifica')
export const verificaEmail = (token) => post('/api/auth/verifica-email', { token })
export const passwordDimenticata = (email) => post('/api/auth/password-dimenticata', { email })
export const reimpostaPassword = (token, nuovaPassword) =>
  post('/api/auth/reimposta-password', { token, nuovaPassword })

// Accesso con Google: la configurazione dice se c'è (clientId è null se è spento)
export const configGoogle = () => get('/api/auth/google/config')
export const accediConGoogle = (credenziale) => post('/api/auth/google', { credenziale })
export const completaRegistrazione = (dati) => post('/api/me/completa-registrazione', dati)
