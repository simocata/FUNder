import { useEffect, useId, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router'
import Avatar from '../Avatar/Avatar.jsx'
import InterruttoreTema from '../InterruttoreTema/InterruttoreTema.jsx'
import styles from './MenuAccount.module.css'

// In alto a destra: la tua foto (o l'iniziale). Cliccandola si apre il menu con le tue pagine e l'uscita.
export default function MenuAccount({ utente, onEsci }) {
  const { pathname } = useLocation()
  const idMenu = useId()
  const radice = useRef(null)
  const bottone = useRef(null)
  const [apertoSu, setApertoSu] = useState(null) // la pagina in cui è stato aperto: cambiando pagina si chiude
  const aperto = apertoSu === pathname
  const chiudi = () => setApertoSu(null)

  // Si chiude anche cliccando fuori o premendo Esc
  useEffect(() => {
    if (!aperto) return
    function fuori(e) {
      if (!radice.current.contains(e.target)) setApertoSu(null)
    }
    function tasto(e) {
      if (e.key !== 'Escape') return
      setApertoSu(null)
      bottone.current.focus()
    }
    document.addEventListener('pointerdown', fuori)
    document.addEventListener('keydown', tasto)
    return () => {
      document.removeEventListener('pointerdown', fuori)
      document.removeEventListener('keydown', tasto)
    }
  }, [aperto])

  return (
    <div
      ref={radice}
      className={styles.radice}
      // Uscendo dal menu con il tasto Tab, si chiude
      onBlur={(e) => e.relatedTarget && !e.currentTarget.contains(e.relatedTarget) && chiudi()}
    >
      <button
        ref={bottone}
        type="button"
        className={styles.bottone}
        aria-label={`Il tuo account, @${utente.username}`}
        aria-expanded={aperto}
        aria-controls={idMenu}
        onClick={() => setApertoSu(aperto ? null : pathname)}
      >
        <Avatar foto={utente.foto} nome={utente.nome || utente.username} dimensione={40} />
        <svg viewBox="0 0 12 8" width="12" height="8" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="m1 1.5 5 5 5-5" />
        </svg>
      </button>
      <div id={idMenu} className={styles.menu} hidden={!aperto}>
        <Link to={`/@${utente.username}`} className={styles.chi} onClick={chiudi}>
          <strong>{utente.nome || utente.username}</strong>
          <span>@{utente.username}</span>
        </Link>
        <Link to={`/@${utente.username}`} onClick={chiudi}>
          Il mio profilo
        </Link>
        <Link to="/i-miei-eventi" onClick={chiudi}>
          I miei eventi
        </Link>
        <Link to="/preferiti" onClick={chiudi}>
          Preferiti
        </Link>
        {utente.ruolo === 'ADMIN' && (
          <Link to="/admin" onClick={chiudi}>
            Dashboard admin
          </Link>
        )}
        <Link to="/impostazioni" onClick={chiudi}>
          Impostazioni
        </Link>
        {/* Sul telefono il tema sta qui (nell'intestazione non c'è posto) */}
        <div className={styles.tema}>
          <span>Tema chiaro</span>
          <InterruttoreTema />
        </div>
        <button type="button" className={styles.esci} onClick={onEsci}>
          Esci
        </button>
      </div>
    </div>
  )
}
