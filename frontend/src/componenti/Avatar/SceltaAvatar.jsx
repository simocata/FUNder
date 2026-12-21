import { useState } from 'react'
import Pulsante from '../Pulsante/Pulsante.jsx'
import { fotoDaIniziali, fotoDaOmino } from './creaFoto.js'
import { comeImmagine, OMINI } from './omini.js'
import styles from './SceltaAvatar.module.css'

// Al posto di una foto: un omino, oppure una o due lettere. onScelta riceve il file da caricare.
export default function SceltaAvatar({ nome, aperta, occupato, onScelta }) {
  const suggerite = nome
    .split(/[\s._]+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((parola) => parola[0])
    .join('')
    .toUpperCase()
  const [iniziali, setIniziali] = useState(suggerite)

  return (
    <details className={styles.scelta} open={aperta}>
      <summary>Scegli un omino o le tue iniziali</summary>
      <ul className={styles.omini}>
        {OMINI.map((omino) => {
          const indirizzo = comeImmagine(omino.svg)
          return (
            <li key={omino.nome}>
              <button
                type="button"
                className={styles.omino}
                aria-label={`Usa l’omino: ${omino.nome}`}
                title={omino.nome}
                disabled={occupato}
                onClick={async () => onScelta(await fotoDaOmino(indirizzo))}
              >
                <img src={indirizzo} alt="" />
              </button>
            </li>
          )
        })}
      </ul>
      <form
        className={styles.iniziali}
        onSubmit={async (e) => {
          e.preventDefault()
          if (iniziali) onScelta(await fotoDaIniziali(iniziali))
        }}
      >
        <label>
          Oppure 1 o 2 lettere{' '}
          <input type="text" value={iniziali} onChange={(e) => setIniziali(e.target.value.trim().toUpperCase().slice(0, 2))} maxLength={2} size={3} />
        </label>
        <Pulsante type="submit" variante="secondario" disabled={occupato || !iniziali}>
          Usa queste lettere
        </Pulsante>
      </form>
    </details>
  )
}
