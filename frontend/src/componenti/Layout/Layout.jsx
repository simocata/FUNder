import { Link, Navigate, NavLink, Outlet, useLocation, ScrollRestoration } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campanella from '../Campanella/Campanella.jsx'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import InterruttoreTema from '../InterruttoreTema/InterruttoreTema.jsx'
import Messaggi from '../Messaggi/Messaggi.jsx'
import MenuAccount from '../MenuAccount/MenuAccount.jsx'
import Piede from '../Piede/Piede.jsx'
import Pulsante from '../Pulsante/Pulsante.jsx'
import Rientro from '../Rientro/Rientro.jsx'
import { SEZIONI } from '../../sezioni.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import styles from './Layout.module.css'

// Dove ricordare il punto della pagina. Alla prima apertura React Router dà a tutte la stessa chiave ("default"):
// si usa l'indirizzo, altrimenti una pagina si aprirebbe scorsa come un'altra vista prima.
const chiaveScorrimento = (posizione) => (posizione.key === 'default' ? posizione.pathname : posizione.key)

// La cornice di tutte le pagine: intestazione con il logo e i pulsanti di accesso.
export default function Layout() {
  const { utente, caricamento, problema, esci, esciDaQuesto, cambiaAccount } = useAutenticazione()
  const { pathname } = useLocation()
  const ritorno = useRitorno()
  // Chi è entrato con Google deve prima finire la registrazione (privacy e termini restano leggibili)
  const incompleto = Boolean(utente) && !utente.registrazioneCompletata
  if (incompleto && !['/completa-registrazione', '/privacy', '/termini'].includes(pathname)) {
    return <Navigate to="/completa-registrazione" replace state={ritorno} />
  }

  return (
    <>
      <header className={styles.intestazione}>
        <Link to="/" className={styles.logo}>
          FUNder
        </Link>
        <nav className={styles.menu} aria-label="Account">
          {/* Sul telefono il tema si cambia dal menu dell'account o dal fondo della pagina */}
          <span className={styles.tema}>
            <InterruttoreTema />
          </span>
          {caricamento || problema ? null : incompleto ? (
            // Esce solo da questo account: se ce n'era un altro collegato, si torna a quello
            <Pulsante variante="secondario" onClick={() => esciDaQuesto()}>
              Esci
            </Pulsante>
          ) : utente ? (
            <>
              <Link to="/eventi/nuovo" className={styles.pubblica} aria-label="Pubblica un evento">
                <span aria-hidden="true">+</span>
                <span className={styles.testoPubblica}>Pubblica</span>
              </Link>
              <Campanella />
              <MenuAccount
                utente={utente}
                onEsci={() => esci()}
                onEsciDaQuesto={() => esciDaQuesto()}
                onCambiaAccount={cambiaAccount}
              />
            </>
          ) : (
            <>
              <Link to="/accedi" state={ritorno}>Accedi</Link>
              <Link to="/registrati" state={ritorno} className={styles.registrati}>
                Registrati
              </Link>
            </>
          )}
        </nav>
        {!incompleto && (
          <nav className={styles.sezioni} aria-label="Sezioni">
            <NavLink to="/" end>
              Tutti
            </NavLink>
            {SEZIONI.map((s) => (
              <NavLink key={s.indirizzo} to={`/sezione/${s.indirizzo}`}>
                {s.titolo}
              </NavLink>
            ))}
          </nav>
        )}
      </header>
      {problema && (
        <div className={styles.problema}>
          <ErroreCaricamento query={problema} cosa="il tuo account" />
        </div>
      )}
      <Outlet />
      <Rientro />
      {/* Cambiando pagina si riparte dall’alto; tornando indietro si ritrova il punto di prima */}
      <ScrollRestoration getKey={chiaveScorrimento} />
      <Piede />
      <Messaggi />
    </>
  )
}
