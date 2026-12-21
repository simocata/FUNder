import { useState } from 'react'
import Pulsante from '../Pulsante/Pulsante.jsx'
import { fotoDaIniziali, fotoDaOmino } from './creaFoto.js'
import { comeImmagine, OMINI } from './omini.js'
import styles from './SceltaAvatar.module.css'

// Quale avatar è in uso: si ricorda nel browser, insieme all'indirizzo della foto che ne è uscita
function ricordato(foto) {
  const [indirizzo, nome] = JSON.parse(localStorage.getItem('avatarScelto') || '[]')
  return foto && indirizzo === foto ? nome : null
}

// Al posto di una foto: un avatar, oppure una o due lettere. onScelta carica il file e restituisce l'indirizzo della foto.
export default function SceltaAvatar({ nome, foto, occupato, onScelta }) {
  const suggerite = nome
    .split(/[\s._]+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((parola) => parola[0])
    .join('')
    .toUpperCase()
  const [iniziali, setIniziali] = useState(suggerite)
  const inUso = ricordato(foto) ?? (foto ? null : OMINI[0].nome)

  async function scegli(avatar, indirizzo) {
    const nuova = await onScelta(await fotoDaOmino(indirizzo))
    if (nuova) localStorage.setItem('avatarScelto', JSON.stringify([nuova, avatar]))
  }

  return (
    <div className={styles.scelta}>
      <h3>Oppure scegli un avatar</h3>
      <ul className={styles.omini}>
        {OMINI.map((omino) => {
          const indirizzo = comeImmagine(omino.svg)
          return (
            <li key={omino.nome}>
              <button
                type="button"
                className={styles.omino}
                aria-label={`Avatar: ${omino.nome}`}
                aria-pressed={inUso === omino.nome}
                title={omino.nome}
                disabled={occupato}
                onClick={() => scegli(omino.nome, indirizzo)}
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
          if (iniziali) await onScelta(await fotoDaIniziali(iniziali))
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
    </div>
  )
}
