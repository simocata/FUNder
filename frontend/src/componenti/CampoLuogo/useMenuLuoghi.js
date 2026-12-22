import { useEffect, useId, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { suggerisciLuoghi } from '../../api/geocodifica.js'

const POSIZIONE = { posizione: true }

// Il "cervello" del menu dei luoghi, da usare con qualsiasi casella di testo:
// mentre scrivi propone i luoghi (Photon / OpenStreetMap) e, se c'è onPosizione,
// in cima c'è sempre «Usa la tua posizione».
//   apriAlClic: il menu si apre appena si clicca la casella (utile con «Usa la tua posizione»)
export function useMenuLuoghi({ valore, onScelta, onPosizione, apriAlClic = false }) {
  const idElenco = useId()
  const [aperto, setAperto] = useState(false)
  const [cercato, setCercato] = useState('')
  const [attivo, setAttivo] = useState(-1) // la voce scelta con le frecce

  // Si cerca quando ci si ferma un attimo, non a ogni lettera
  useEffect(() => {
    const attesa = setTimeout(() => setCercato(valore.trim()), 350)
    return () => clearTimeout(attesa)
  }, [valore])

  const { data } = useQuery({
    queryKey: ['suggerimenti', cercato],
    queryFn: () => suggerisciLuoghi(cercato),
    enabled: aperto && cercato.length >= 3,
    staleTime: 5 * 60_000,
    retry: false,
  })
  const suggerimenti = aperto && valore.trim().length >= 3 ? (data ?? []) : []
  const voci = aperto ? [...(onPosizione ? [POSIZIONE] : []), ...suggerimenti] : []

  function scegli(voce) {
    setAperto(false)
    setAttivo(-1)
    if (voce.posizione) onPosizione()
    else onScelta(voce)
  }

  function tasto(e) {
    if (e.key === 'Escape') {
      setAperto(false)
      return
    }
    if (voci.length === 0) return
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault()
      const passo = e.key === 'ArrowDown' ? 1 : -1
      setAttivo((a) => (a < 0 && passo < 0 ? voci.length - 1 : (a + passo + voci.length) % voci.length))
    } else if (e.key === 'Enter' && voci[attivo]) {
      e.preventDefault() // Invio sceglie la voce, non invia il modulo
      scegli(voci[attivo])
    }
  }

  return {
    // Da passare alla casella di testo
    casella: {
      role: 'combobox',
      'aria-autocomplete': 'list',
      'aria-expanded': voci.length > 0,
      'aria-controls': idElenco,
      'aria-activedescendant': voci[attivo] ? `${idElenco}-${attivo}` : undefined,
      autoComplete: 'off',
      onKeyDown: tasto,
      onBlur: () => setAperto(false),
      onClick: apriAlClic ? () => setAperto(true) : undefined,
    },
    // Da chiamare quando cambia il testo (riapre il menu)
    scritto: () => {
      setAperto(true)
      setAttivo(-1)
    },
    chiudi: () => setAperto(false),
    menu: { idElenco, voci, attivo, scegli },
  }
}
