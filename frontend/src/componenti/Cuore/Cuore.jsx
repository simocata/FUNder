import { useState } from 'react'
import { usePreferiti } from './usePreferiti.js'
import styles from './Cuore.module.css'

export const FORMA_CUORE = 'M12 20.5C5 15.8 2.5 12.3 2.5 8.8 2.5 6 4.7 4 7.2 4c1.9 0 3.7 1.1 4.8 2.9C13.1 5.1 14.9 4 16.8 4c2.5 0 4.7 2 4.7 4.8 0 3.5-2.5 7-9.500 11.7Z'

// Il pulsante a cuore: aggiunge l'evento ai preferiti.
export default function Cuore({ evento, className = '' }) {
  const { haCuore, alterna, occupato } = usePreferiti()
  const acceso = haCuore(evento.id)
  const [battito, setBattito] = useState(0) // cambia a ogni clic: fa ripartire l'animazione
  return (
    <button
      type="button"
      className={`${styles.cuore} ${className}`}
      data-battito={battito % 2}
      aria-pressed={acceso}
      aria-label={`Preferito: ${evento.titolo}`}
      title={acceso ? 'Togli dai preferiti' : 'Metti tra i preferiti'}
      disabled={occupato}
      onClick={() => {
        if (!acceso) setBattito((b) => b + 1)
        alterna(evento.id)
      }}
    >
      <svg viewBox="0 0 24 24" width="22" height="22" fill={acceso ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="2" strokeLinejoin="round" aria-hidden="true">
        <path d={FORMA_CUORE} />
      </svg>
    </button>
  )
}
