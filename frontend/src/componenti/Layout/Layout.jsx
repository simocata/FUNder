import { Link, Outlet } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Pulsante from '../Pulsante/Pulsante.jsx'
import styles from './Layout.module.css'

// La cornice di tutte le pagine: intestazione con il logo e i pulsanti di accesso.
export default function Layout() {
  const { utente, caricamento, esci } = useAutenticazione()

  return (
    <>
      <header className={styles.intestazione}>
        <Link to="/" className={styles.logo}>
          FUNder
        </Link>
        <nav className={styles.menu} aria-label="Account">
          {caricamento ? null : utente ? (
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
        </nav>
      </header>
      <Outlet />
      <footer className={styles.piede}>
        <Link to="/privacy">Privacy</Link>
        <Link to="/termini">Termini d&apos;uso</Link>
      </footer>
    </>
  )
}
