import { Link, Navigate, Outlet, useLocation, ScrollRestoration } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import InterruttoreTema from '../InterruttoreTema/InterruttoreTema.jsx'
import Piede from '../Piede/Piede.jsx'
import Pulsante from '../Pulsante/Pulsante.jsx'
import styles from './Layout.module.css'

// La cornice di tutte le pagine: intestazione con il logo e i pulsanti di accesso.
export default function Layout() {
  const { utente, caricamento, esci } = useAutenticazione()
  const { pathname } = useLocation()
  // Chi è entrato con Google deve prima finire la registrazione (privacy e termini restano leggibili)
  const incompleto = Boolean(utente) && !utente.registrazioneCompletata
  if (incompleto && !['/completa-registrazione', '/privacy', '/termini'].includes(pathname)) {
    return <Navigate to="/completa-registrazione" replace />
  }

  return (
    <>
      <header className={styles.intestazione}>
        <Link to="/" className={styles.logo}>
          FUNder
        </Link>
        <nav className={styles.menu} aria-label="Account">
          {caricamento ? null : incompleto ? (
            <Pulsante variante="secondario" onClick={() => esci()}>
              Esci
            </Pulsante>
          ) : utente ? (
            <>
              <Link to="/i-miei-eventi">I miei eventi</Link>
              {utente.ruolo === 'ADMIN' && <Link to="/admin">Admin</Link>}
              <Link to="/impostazioni">Impostazioni</Link>
              <Link to={`/@${utente.username}`} className={styles.nome}>
                @{utente.username}
              </Link>
              <Pulsante variante="secondario" onClick={() => esci()}>
                Esci
              </Pulsante>
            </>
          ) : (
            <>
              <Link to="/accedi">Accedi</Link>
              <Link to="/registrati" className={styles.registrati}>
                Registrati
              </Link>
            </>
          )}
          <InterruttoreTema />
        </nav>
      </header>
      <Outlet />
      {/* Cambiando pagina si riparte dall’alto; tornando indietro si ritrova il punto di prima */}
      <ScrollRestoration />
      <Piede />
    </>
  )
}
