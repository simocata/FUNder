import { Link, useLocation } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import InterruttoreTema from '../InterruttoreTema/InterruttoreTema.jsx'
import { useRitorno } from '../../utilita/useRitorno.js'
import styles from './Piede.module.css'

// L'invito a pubblicare compare solo dove si sfogliano eventi, non sopra i moduli
const PAGINE_CON_INVITO = [/^\/$/, /^\/eventi\/\d+$/, /^\/@/]

// Il fondo di tutte le pagine: un invito a pubblicare e le colonne di link.
export default function Piede() {
  const { utente } = useAutenticazione()
  const { pathname } = useLocation()
  const ritorno = useRitorno()
  const conInvito = PAGINE_CON_INVITO.some((p) => p.test(pathname))

  return (
    <footer className={styles.piede}>
      {conInvito && (
        <section className={styles.invito} aria-labelledby="titolo-invito">
          <div>
            <h2 id="titolo-invito">Organizzi qualcosa?</h2>
            <p>Pubblica il tuo evento e fallo scoprire a chi abita vicino.</p>
          </div>
          <Link to={utente ? '/eventi/nuovo' : '/registrati'} className={styles.azione}>
            {utente ? 'Pubblica un evento' : 'Crea un account'}
          </Link>
        </section>
      )}

      <div className={styles.fondo}>
        <div className={styles.colonne}>
          <div>
            <p className={styles.marchio}>FUNder</p>
            <p>Concerti, mercatini, aperitivi: quello che succede intorno a te, in un posto solo.</p>
          </div>
          <nav aria-labelledby="piede-scopri">
            <h2 id="piede-scopri">Scopri</h2>
            <Link to="/">Tutti gli eventi</Link>
            <Link to={utente ? '/eventi/nuovo' : '/registrati'}>Pubblica un evento</Link>
          </nav>
          <nav aria-labelledby="piede-account">
            <h2 id="piede-account">Il tuo account</h2>
            {utente ? (
              <>
                <Link to={`/@${utente.username}`}>Il tuo profilo</Link>
                <Link to="/i-miei-eventi">I miei eventi</Link>
                <Link to="/impostazioni">Impostazioni</Link>
              </>
            ) : (
              <>
                <Link to="/accedi" state={ritorno}>Accedi</Link>
                <Link to="/registrati" state={ritorno}>Registrati</Link>
              </>
            )}
          </nav>
        </div>
        <div className={styles.legale}>
          <span className={styles.tema}>
            © {new Date().getFullYear()} FUNder
            <InterruttoreTema />
          </span>
          <span className={styles.note}>
            <Link to="/assistenza">Assistenza</Link>
            <Link to="/privacy">Privacy</Link>
            <Link to="/termini">Termini d&apos;uso</Link>
          </span>
        </div>
      </div>
    </footer>
  )
}
