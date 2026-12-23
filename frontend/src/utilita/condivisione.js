import { formattaPrezzo } from './date.js'

// Il messaggio da mandare su WhatsApp (o con "Altre app…") quando si condivide un evento.
// Usa la formattazione di WhatsApp: *grassetto* e _corsivo_. Le righe che non servono non ci sono.

// Un'emoji per la categoria più caratteristica (in quest'ordine: Concerti vince su All'aperto); se nessuna, la stella
const EMOJI_CATEGORIA = {
  concerti: '🎸',
  musica: '🎶',
  mangiare: '🍝',
  bere: '🍹',
  sport: '🏃',
  cultura: '🏛️',
  arte: '🎨',
  famiglia: '👨‍👩‍👧',
  'all-aperto': '🌳',
  mercatini: '🛍️',
  cinema: '🎬',
  letteratura: '📚',
}

const LUNGHEZZA_ANTEPRIMA = 160

// "Domenica 27 dicembre, ore 22:00 – 01:00"; "Stasera, ore 21:00" e "Domani, giovedì 24 dicembre, ore 18:00"
function quando(evento, adesso) {
  const inizio = new Date(evento.inizio)
  const giorno = new Intl.DateTimeFormat('it-IT', { weekday: 'long', day: 'numeric', month: 'long' }).format(inizio)
  const ora = (d) => new Intl.DateTimeFormat('it-IT', { hour: '2-digit', minute: '2-digit' }).format(d)
  const domani = new Date(adesso)
  domani.setDate(adesso.getDate() + 1)
  let quale = `${giorno.charAt(0).toUpperCase()}${giorno.slice(1)}`
  if (inizio.toDateString() === adesso.toDateString()) quale = inizio.getHours() >= 17 ? 'Stasera' : 'Oggi'
  else if (inizio.toDateString() === domani.toDateString()) quale = `Domani, ${giorno}`
  let testo = `${quale}, ore ${ora(inizio)}`
  if (evento.fine) {
    const fine = new Date(evento.fine)
    const ore = (fine - inizio) / 3_600_000
    if (ore > 0 && ore < 24) testo += ` – ${ora(fine)}`
  }
  return testo
}

// Il primo pezzo della descrizione, tagliato a una parola intera
function anteprima(descrizione) {
  const testo = (descrizione ?? '').replace(/\s+/g, ' ').trim()
  if (testo.length <= LUNGHEZZA_ANTEPRIMA) return testo
  const taglio = testo.slice(0, LUNGHEZZA_ANTEPRIMA)
  return `${taglio.slice(0, taglio.lastIndexOf(' ')).replace(/[,;:.]$/, '')}…`
}

// *, _ e ~ cambiano il testo su WhatsApp: dentro titoli e descrizioni li togliamo dagli estremi delle parole
function pulisci(testo) {
  return testo.replace(/(^|\s)[*_~]+|[*_~]+(?=\s|$)/g, '$1')
}

function posti(evento) {
  if (!evento.iscrizioniAperte) return null
  if (evento.postiMassimi == null) return '✍️ Iscrizione sul sito'
  const rimasti = evento.postiMassimi - (evento.postiOccupati ?? 0)
  if (rimasti <= 0) return '✍️ Posti esauriti: c’è la lista d’attesa'
  if (rimasti <= 10) return `✍️ Iscrizione sul sito: ${rimasti === 1 ? 'ultimo posto' : `ultimi ${rimasti} posti`}!`
  return '✍️ Iscrizione sul sito, posti limitati'
}

// "Cantina 33, Via Vigevano, Milano", ma senza ripetere il nome se l'indirizzo lo contiene già
function dove(evento) {
  const { luogo, indirizzo } = evento
  if (!indirizzo) return luogo
  if (!luogo || indirizzo.toLowerCase().includes(luogo.toLowerCase())) return indirizzo
  return `${luogo}, ${indirizzo}`
}

export function messaggioCondivisione(evento, link, adesso = new Date()) {
  const slug = new Set(evento.categorie.map((c) => c.slug))
  const emoji = Object.entries(EMOJI_CATEGORIA).find(([chiave]) => slug.has(chiave))?.[1] ?? '✨'
  const luogo = dove(evento)
  const prezzo = Number(evento.prezzo) === 0 ? 'Ingresso gratuito' : formattaPrezzo(evento.prezzo)
  const chiCiVa = evento.ciVanno > 1 ? `🙌 ${evento.ciVanno} persone ci vanno già` : null
  const organizzatore = evento.organizzatore.nome || `@${evento.organizzatore.username}`
  const descrizione = anteprima(evento.descrizione)

  return [
    `${emoji} *${pulisci(evento.titolo)}*`,
    '',
    `📅 ${quando(evento, adesso)}`,
    `📍 ${luogo}`,
    `🎟️ ${prezzo}`,
    posti(evento),
    chiCiVa,
    descrizione && '',
    descrizione && `_${pulisci(descrizione)}_`,
    '',
    `Organizza ${organizzatore}`,
    `Ci vieni? 👉 ${link}`,
  ]
    .filter((riga) => riga !== null && riga !== undefined && riga !== false)
    .join('\n')
}
