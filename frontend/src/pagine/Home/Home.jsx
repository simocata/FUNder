import { Link } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import styles from './Home.module.css'

// La home: per ora quasi vuota. Qui arriveranno i filtri e l'elenco degli eventi.
export default function Home() {
  const { utente } = useAutenticazione()

  return (
    <main className={styles.pagina}>
      <h1 className={styles.titolo}>FUNder</h1>
      <p>Cosa facciamo stasera? Presto qui troverai gli eventi in zona.</p>
      {utente && !utente.emailVerificata && (
        <p role="status" className={styles.avviso}>
          Conferma la tua email: ti abbiamo scritto un link a <strong>{utente.email}</strong>. Ti servirà per
          pubblicare eventi.
        </p>
      )}
      {!utente && (
        <p>
          <Link to="/registrati">Crea un account</Link> per pubblicare i tuoi eventi.
        </p>
      )}
    </main>
  )
}
