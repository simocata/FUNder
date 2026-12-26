// Il "centralino" di tutte le chiamate al backend.
// Le pagine NON usano mai fetch direttamente: usano le funzioni di auth.js, eventi.js, ...
//
// Cosa fa per noi:
//  - manda sempre il cookie di sessione (credentials);
//  - aggiunge il timbro CSRF (copiato dal cookie XSRF-TOKEN) alle richieste che cambiano qualcosa;
//  - trasforma gli errori del backend ({codice, messaggio, campo}) in un ErroreApi leggibile;
//  - non aspetta all'infinito: dopo 15 secondi senza risposta lo dice.

export const SESSIONE_FINITA = 'funder:sessione-finita'

// Dopo quanto smettere di aspettare una risposta. Con le foto si aspetta di più: da telefono possono volerci minuti.
const ATTESA = 15_000
const ATTESA_FILE = 180_000

export class ErroreApi extends Error {
  constructor(stato, codice, messaggio, campo = null) {
    super(messaggio)
    this.stato = stato
    this.codice = codice
    this.campo = campo
  }
}

function leggiCookie(nome) {
  const trovato = document.cookie.split('; ').find((c) => c.startsWith(nome + '='))
  return trovato ? decodeURIComponent(trovato.split('=')[1]) : null
}

// Il backend manda il timbro CSRF in un cookie a ogni risposta. Se per caso non c'è ancora
// (prima richiesta in assoluto), ne chiediamo uno con una richiesta innocua.
async function timbroCsrf(signal) {
  if (!leggiCookie('XSRF-TOKEN')) {
    await fetch('/api/me', { credentials: 'same-origin', signal })
  }
  return leggiCookie('XSRF-TOKEN')
}

async function invia(metodo, indirizzo, corpo, giaRiprovato = false) {
  const intestazioni = { Accept: 'application/json' }
  // Con FormData (file) il browser scrive da solo il Content-Type, con il "confine" tra le parti
  const conFile = corpo instanceof FormData
  if (corpo !== undefined && !conFile) intestazioni['Content-Type'] = 'application/json'
  const signal = AbortSignal.timeout?.(conFile ? ATTESA_FILE : ATTESA) // i browser vecchi non ce l'hanno: aspettano e basta

  let risposta
  let testo
  try {
    if (metodo !== 'GET') {
      const timbro = await timbroCsrf(signal)
      if (timbro) intestazioni['X-XSRF-TOKEN'] = timbro
    }
    risposta = await fetch(indirizzo, {
      method: metodo,
      credentials: 'same-origin',
      headers: intestazioni,
      body: corpo === undefined ? undefined : conFile ? corpo : JSON.stringify(corpo),
      signal,
    })
    testo = await risposta.text()
  } catch (e) {
    if (e.name === 'TimeoutError') {
      throw new ErroreApi(
        0,
        'TEMPO_SCADUTO',
        metodo === 'GET'
          ? 'Il server ci mette troppo a rispondere. Riprova tra poco.'
          : 'Il server ci mette troppo a rispondere. Prima di riprovare, ricarica la pagina e controlla se è già andata a buon fine.',
      )
    }
    throw new ErroreApi(0, 'RETE', 'Non riesco a raggiungere il server. Controlla la connessione e riprova.')
  }

  let dati = null
  if (testo) {
    try {
      dati = JSON.parse(testo)
    } catch {
      dati = null
    }
  }

  if (!risposta.ok) {
    // Timbro CSRF scaduto o mancante: lo rinnoviamo e riproviamo una volta sola
    if (dati?.codice === 'CSRF_NON_VALIDO' && !giaRiprovato) {
      document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/'
      return invia(metodo, indirizzo, corpo, true)
    }
    // La sessione è finita (scaduta, account sospeso...): il sito deve smettere di mostrarti come loggato
    if (dati?.codice === 'NON_AUTENTICATO' || dati?.codice === 'SESSIONE_NON_VALIDA') {
      window.dispatchEvent(new Event(SESSIONE_FINITA))
    }
    throw new ErroreApi(
      risposta.status,
      dati?.codice ?? 'ERRORE',
      dati?.messaggio ?? 'Qualcosa è andato storto, riprova più tardi',
      dati?.campo ?? null,
    )
  }
  return dati
}

export const get = (indirizzo) => invia('GET', indirizzo)
export const post = (indirizzo, corpo) => invia('POST', indirizzo, corpo ?? {})
export const put = (indirizzo, corpo) => invia('PUT', indirizzo, corpo ?? {})
export const patch = (indirizzo, corpo) => invia('PATCH', indirizzo, corpo ?? {})
export const del = (indirizzo, corpo) => invia('DELETE', indirizzo, corpo)
