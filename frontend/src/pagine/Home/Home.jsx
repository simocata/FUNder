import { useState } from 'react'
import { Link } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import styles from './Home.module.css'

// La home: per ora quasi vuota. Qui arriveranno i filtri e l'elenco degli eventi.
export default function Home() {
  const { utente } = useAutenticazione()
  const [reinvio, setReinvio] = useState({ stato: 'fermo', messaggio: '' }) // fermo | invio | ok | errore

  async function rimandaEmail() {
    setReinvio({ stato: 'invio', messaggio: '' })
    try {
      await api.reinviaVerifica()
      setReinvio({ stato: 'ok', messaggio: 'Fatto: ti abbiamo scritto un nuovo link.' })
    } catch (e) {
      setReinvio({ stato: 'errore', messaggio: e.messaggio ?? 'Non riusciamo a inviarla ora, riprova più tardi.' })
    }
  }

  return (
    <main className={styles.pagina}>
      <h1 className={styles.titolo}>FUNder</h1>
      <p>Cosa facciamo stasera? Presto qui troverai gli eventi in zona.</p>
      {utente && !utente.emailVerificata && (
        <p role="status" className={styles.avviso}>
          Conferma la tua email: ti abbiamo scritto un link a <strong>{utente.email}</strong>. Ti servirà per
          pubblicare eventi.{' '}
          <button type="button" onClick={rimandaEmail} disabled={reinvio.stato === 'invio'}>
            Rimandami l’email
          </button>
          {reinvio.messaggio && <span> {reinvio.messaggio}</span>}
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
