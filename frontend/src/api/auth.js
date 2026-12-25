import { ErroreApi, get, post, put } from './client.js'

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
// aggiungi=true: «Aggiungi un account» (il browser ricorda anche gli account già entrati)
export const accedi = (identificativo, password, aggiungi = false) =>
  post('/api/auth/login', { identificativo, password, aggiungi })
export const esci = () => post('/api/auth/logout')
export const usernameDisponibile = (username) =>
  get('/api/auth/username-disponibile?username=' + encodeURIComponent(username))
export const reinviaVerifica = () => post('/api/me/reinvia-verifica')
export const verificaEmail = (token) => post('/api/auth/verifica-email', { token })
// Dalle impostazioni. Il link di "cambia email" arriva al nuovo indirizzo e apre /verifica-email?cambio=1&token=…
export const cambiaPassword = (passwordAttuale, nuovaPassword) => put('/api/me/password', { passwordAttuale, nuovaPassword })
export const cambiaEmail = (nuovaEmail, passwordAttuale) => post('/api/me/cambia-email', { nuovaEmail, passwordAttuale })
export const confermaCambioEmail = (token) => post('/api/auth/conferma-cambio-email', { token })
export const passwordDimenticata = (email) => post('/api/auth/password-dimenticata', { email })
export const reimpostaPassword = (token, nuovaPassword) =>
  post('/api/auth/reimposta-password', { token, nuovaPassword })

// Accesso con Google: la configurazione dice se c'è (clientId è null se è spento)
export const configGoogle = () => get('/api/auth/google/config')
export const accediConGoogle = (credenziale, aggiungi = false) => post('/api/auth/google', { credenziale, aggiungi })
export const completaRegistrazione = (dati) => post('/api/me/completa-registrazione', dati)

// Cambio account stile Instagram (al massimo 5 account per browser)
export const accountCollegati = () => get('/api/me/account-collegati')
export const cambiaAccount = (id) => post('/api/me/account-collegati/cambia', { id })
// Esce solo dall'account attivo: risponde con l'account a cui si passa, o null se non ne restano altri
export const esciDaQuesto = () => post('/api/me/account-collegati/esci')
