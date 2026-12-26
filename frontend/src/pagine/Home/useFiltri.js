import { useCallback, useMemo } from 'react'
import { useLocation, useNavigate } from 'react-router'

// I filtri della home stanno nell'indirizzo della pagina (es. /?quando=weekend&prezzo=gratis):
// tornando indietro si ritrovano, e una ricerca si può mandare a un amico.
const SEMPRE = { categoria: '', prezzo: 'tutti', quando: 'sempre', dal: '', al: '', q: '', raggio: '25', vista: 'elenco', pagina: 0 }

const uno = (valore, ammessi, altrimenti) => (ammessi.includes(valore) ? valore : altrimenti)
const giorno = (valore) => (/^\d{4}-\d{2}-\d{2}$/.test(valore ?? '') && !Number.isNaN(Date.parse(valore)) ? valore : '')

function leggiVicino(p, stato) {
  // Una città scelta sta nell'indirizzo. La posizione di chi guarda no: si vedrebbe dove abita nei link condivisi.
  // Resta nella memoria di questa pagina del browser (lo "stato" della cronologia).
  if (!p.has('lat') || !p.has('lng')) return stato?.vicino ?? null
  const lat = Number(p.get('lat'))
  const lng = Number(p.get('lng'))
  if (!(Math.abs(lat) <= 90 && Math.abs(lng) <= 180)) return null
  return { lat, lng, etichetta: (p.get('dove') || 'il punto scelto').slice(0, 100) }
}

// L'indirizzo può scriverlo chiunque: quello che non ha senso vale come "nessun filtro"
export function leggiFiltri(search, stato) {
  const p = new URLSearchParams(search)
  return {
    categoria: (p.get('categoria') ?? '').slice(0, 60),
    prezzo: uno(p.get('prezzo'), ['gratis', '10', '20'], SEMPRE.prezzo),
    quando: uno(p.get('quando'), ['stasera', 'weekend', 'date'], SEMPRE.quando),
    dal: giorno(p.get('dal')),
    al: giorno(p.get('al')),
    q: (p.get('q') ?? '').slice(0, 100),
    raggio: uno(p.get('raggio'), ['5', '10', '25', '50', '100'], SEMPRE.raggio),
    vista: uno(p.get('vista'), ['mappa'], SEMPRE.vista),
    pagina: /^\d{1,4}$/.test(p.get('pagina') ?? '') ? Math.max(Number(p.get('pagina')) - 1, 0) : 0,
    vicino: leggiVicino(p, stato),
  }
}

function scrivi(filtri) {
  const p = new URLSearchParams()
  for (const chiave of ['q', 'categoria', 'quando', 'dal', 'al', 'prezzo']) {
    if (filtri[chiave] !== SEMPRE[chiave]) p.set(chiave, filtri[chiave])
  }
  if (filtri.quando !== 'date') {
    p.delete('dal')
    p.delete('al')
  }
  const { vicino } = filtri
  if (vicino && !vicino.mia) {
    p.set('dove', vicino.etichetta)
    p.set('lat', String(vicino.lat))
    p.set('lng', String(vicino.lng))
  }
  if (vicino && filtri.raggio !== SEMPRE.raggio) p.set('raggio', filtri.raggio)
  if (filtri.vista !== SEMPRE.vista) p.set('vista', filtri.vista)
  if (filtri.pagina > 0) p.set('pagina', String(filtri.pagina + 1))
  return { search: p.toString(), stato: vicino?.mia ? { vicino } : null }
}

export function useFiltri() {
  const { search, state } = useLocation()
  const navigate = useNavigate()
  const filtri = useMemo(() => leggiFiltri(search, state), [search, state])

  // Cambia solo i filtri indicati; se non si dice la pagina, si riparte dalla prima.
  // Legge l'indirizzo di adesso (non quello di quando la pagina è stata disegnata): due cambi vicini non si cancellano.
  const cambia = useCallback(
    (cambi) => {
      if (window.location.pathname !== '/') return // una risposta arrivata dopo aver cambiato pagina
      const adesso = leggiFiltri(window.location.search, window.history.state?.usr)
      const nuovi = { ...adesso, pagina: 0, ...(typeof cambi === 'function' ? cambi(adesso) : cambi) }
      const { search: nuova, stato } = scrivi(nuovi)
      // Un filtro prende il posto del precedente (Indietro esce dalla home); una nuova pagina di risultati no
      navigate({ pathname: '/', search: nuova }, { replace: !('pagina' in cambi), preventScrollReset: true, state: stato })
    },
    [navigate],
  )
  const azzera = useCallback(() => cambia({ ...SEMPRE, vicino: null, vista: leggiFiltri(window.location.search).vista }), [cambia])
  return { filtri, cambia, azzera }
}
