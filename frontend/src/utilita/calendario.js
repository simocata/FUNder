// "Aggiungi al calendario": un link per Google Calendar e un file .ics (va bene per Apple, Outlook e gli altri).

const DURATA_PRESUNTA_MS = 2 * 60 * 60 * 1000

function fineDi(evento) {
  return evento.fine ? new Date(evento.fine) : new Date(new Date(evento.inizio).getTime() + DURATA_PRESUNTA_MS)
}

// 2026-12-24T19:00:00Z -> 20261224T190000Z
const formato = (data) => data.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '')

const luogoCompleto = (evento) => [evento.luogo, evento.indirizzo].filter(Boolean).join(', ')

export function linkGoogleCalendar(evento, indirizzoPagina) {
  const parametri = new URLSearchParams({
    action: 'TEMPLATE',
    text: evento.titolo,
    dates: `${formato(new Date(evento.inizio))}/${formato(fineDi(evento))}`,
    details: [evento.descrizione, indirizzoPagina].filter(Boolean).join('\n\n'),
    location: luogoCompleto(evento),
  })
  return `https://calendar.google.com/calendar/render?${parametri}`
}

// Nel formato .ics i testi vanno "protetti": \ ; , e gli a capo
const proteggi = (testo) => String(testo ?? '').replace(/\\/g, '\\\\').replace(/;/g, '\\;').replace(/,/g, '\\,').replace(/\r?\n/g, '\\n')

export function contenutoIcs(evento, indirizzoPagina, adesso = new Date()) {
  const righe = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//FUNder//IT',
    'CALSCALE:GREGORIAN',
    'BEGIN:VEVENT',
    `UID:evento-${evento.id}@funder`,
    `DTSTAMP:${formato(adesso)}`,
    `DTSTART:${formato(new Date(evento.inizio))}`,
    `DTEND:${formato(fineDi(evento))}`,
    `SUMMARY:${proteggi(evento.titolo)}`,
    `LOCATION:${proteggi(luogoCompleto(evento))}`,
    `DESCRIPTION:${proteggi([evento.descrizione, indirizzoPagina].filter(Boolean).join('\n\n'))}`,
    `URL:${indirizzoPagina}`,
    'END:VEVENT',
    'END:VCALENDAR',
  ]
  return righe.join('\r\n') + '\r\n'
}

export function scaricaIcs(evento, indirizzoPagina) {
  const file = new Blob([contenutoIcs(evento, indirizzoPagina)], { type: 'text/calendar;charset=utf-8' })
  const indirizzo = URL.createObjectURL(file)
  const a = document.createElement('a')
  a.href = indirizzo
  a.download = `evento-${evento.id}.ics`
  document.body.append(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(indirizzo), 1000)
}
