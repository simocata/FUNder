import { useEffect, useId, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { suggerisciLuoghi } from '../../api/geocodifica.js'
import Campo from '../Campo/Campo.jsx'
import styles from './CampoLuogo.module.css'

// Una casella che, mentre scrivi, propone i luoghi in un menu a tendina.
// Si può sempre ignorare il menu e scrivere quello che si vuole.
export default function CampoLuogo({ valore, onChange, onScelta, ...resto }) {
  const idElenco = useId()
  const [aperto, setAperto] = useState(false) // solo dopo che si è scritto qualcosa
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
  const voci = aperto && valore.trim().length >= 3 ? (data ?? []) : []

  function scegli(voce) {
    setAperto(false)
    onScelta(voce)
  }

  function tasto(e) {
    if (voci.length === 0) return
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault()
      const passo = e.key === 'ArrowDown' ? 1 : -1
      setAttivo((a) => (a < 0 && passo < 0 ? voci.length - 1 : (a + passo + voci.length) % voci.length))
    } else if (e.key === 'Enter' && voci[attivo]) {
      e.preventDefault() // Invio sceglie la voce, non pubblica l'evento
      scegli(voci[attivo])
    } else if (e.key === 'Escape') {
      setAperto(false)
    }
  }

  return (
    <div className={styles.involucro}>
      <Campo
        {...resto}
        valore={valore}
        onChange={(testo) => {
          setAperto(true)
          setAttivo(-1)
          onChange(testo)
        }}
        role="combobox"
        aria-autocomplete="list"
        aria-expanded={voci.length > 0}
        aria-controls={idElenco}
        aria-activedescendant={voci[attivo] ? `${idElenco}-${attivo}` : undefined}
        autoComplete="off"
        onKeyDown={tasto}
        onBlur={() => setAperto(false)}
      />
      <ul id={idElenco} role="listbox" className={styles.elenco} hidden={voci.length === 0}>
        {voci.map((voce, i) => (
          <li
            key={`${voce.nome}|${voce.indirizzo}`}
            id={`${idElenco}-${i}`}
            role="option"
            aria-selected={i === attivo}
            className={styles.voce}
            // mousedown prima del "blur": altrimenti il menu si chiude prima del clic
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => scegli(voce)}
          >
            <strong>{voce.nome || voce.indirizzo}</strong>
            {voce.nome && <span>{voce.indirizzo}</span>}
          </li>
        ))}
        {/* La licenza di OpenStreetMap chiede di dire da dove vengono i dati */}
        <li role="presentation" className={styles.fonte}>
          Dati © OpenStreetMap
        </li>
      </ul>
    </div>
  )
}
