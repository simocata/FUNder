// Piccoli aiuti per date e prezzi. Il backend parla in "istanti" (es. 2026-12-14T19:00:00Z);
// il sito li mostra nell'ora di chi guarda.

export function formattaDataOra(iso) {
  return new Intl.DateTimeFormat('it-IT', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

// Per il foglietto di calendario sulle schede: { giorno: '27', mese: 'dic' }
export function giornoEMese(iso) {
  const data = new Date(iso)
  return {
    giorno: String(data.getDate()),
    mese: new Intl.DateTimeFormat('it-IT', { month: 'short' }).format(data),
  }
}

// "stasera", "domani", altrimenti il giorno: per l'evento in primo piano
export function quandoInBreve(iso, adesso = new Date()) {
  const data = new Date(iso)
  const domani = new Date(adesso)
  domani.setDate(adesso.getDate() + 1)
  if (data.toDateString() === adesso.toDateString()) return data.getHours() >= 17 ? 'stasera' : 'oggi'
  if (data.toDateString() === domani.toDateString()) return 'domani'
  return new Intl.DateTimeFormat('it-IT', { weekday: 'long', day: 'numeric', month: 'long' }).format(data)
}

export function formattaPrezzo(prezzo) {
  const numero = Number(prezzo)
  if (numero === 0) return 'Gratis'
  return numero.toLocaleString('it-IT', { style: 'currency', currency: 'EUR' })
}

// Il campo <input type="datetime-local"> lavora con testi tipo "2026-12-14T20:00" nell'ora locale.
export function inputDaIso(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const due = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${due(d.getMonth() + 1)}-${due(d.getDate())}T${due(d.getHours())}:${due(d.getMinutes())}`
}

export function isoDaInput(valore) {
  return valore ? new Date(valore).toISOString() : null
}

// "Quando": calcola l'intervallo dal/al nell'ora di chi guarda.
// stasera = da adesso fino alle 4 di notte; weekend = da venerdì sera a lunedì alle 4.
export function intervalloQuando(scelta, adesso = new Date()) {
  const alle = (data, ora) => {
    const d = new Date(data)
    d.setHours(ora, 0, 0, 0)
    return d
  }
  if (scelta === 'stasera') {
    const fine = new Date(adesso)
    // Prima delle 4 la "serata" è ancora quella di ieri: finisce alle 4 di stamattina
    if (adesso.getHours() >= 4) fine.setDate(fine.getDate() + 1)
    return { dal: adesso, al: alle(fine, 4) }
  }
  if (scelta === 'weekend') {
    const giorno = adesso.getDay() // 0 = domenica ... 6 = sabato
    const dalVenerdi = new Date(adesso)
    dalVenerdi.setDate(adesso.getDate() + ((5 - giorno + 7) % 7))
    const lunedi = new Date(dalVenerdi)
    lunedi.setDate(dalVenerdi.getDate() + 3)
    const inizio = alle(dalVenerdi, 18)
    const dentroAlWeekend = giorno === 0 || giorno === 6 || (giorno === 5 && adesso >= inizio)
    if (giorno === 0) {
      // domenica: il weekend finisce lunedì alle 4
      const lunediSeguente = new Date(adesso)
      lunediSeguente.setDate(adesso.getDate() + 1)
      return { dal: adesso, al: alle(lunediSeguente, 4) }
    }
    return { dal: dentroAlWeekend ? adesso : inizio, al: alle(lunedi, 4) }
  }
  return {}
}

// "Scegli le date": due giorni (testi tipo "2026-12-24" del campo <input type="date">), nell'ora di chi guarda.
// Dal = dall'inizio del primo giorno; al = fino alla fine dell'ultimo (se manca, vale il primo giorno).
export function intervalloDate(dalGiorno, alGiorno) {
  const inizio = (giorno) => (giorno ? new Date(`${giorno}T00:00:00`) : null)
  const dal = inizio(dalGiorno)
  const ultimo = inizio(alGiorno || dalGiorno)
  const al = ultimo ? new Date(ultimo.getTime()) : null
  if (al) al.setHours(23, 59, 59, 999)
  return { dal: dal ?? undefined, al: al ?? undefined }
}
