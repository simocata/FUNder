import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// La pagina del link "nuova password": /reimposta-password?token=...
export default function ReimpostaPassword() {
  useTitolo('Nuova password')
  const [parametri] = useSearchParams()
  const token = parametri.get('token')
  const { dimentica } = useAutenticazione()
  const [password, setPassword] = useState('')
  const [errore, setErrore] = useState(null)
  const [fatto, setFatto] = useState(false)
  const [invioInCorso, setInvioInCorso] = useState(false)

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      await api.reimpostaPassword(token, password)
      dimentica() // il backend ha chiuso tutte le sessioni, anche questa
      setFatto(true)
    } catch (e) {
      setErrore(e.message)
      setInvioInCorso(false)
    }
  }

  if (!token) {
    return (
      <main className={styles.pagina}>
        <h1>Nuova password</h1>
        <p className={styles.erroreGenerale}>Il link non è completo. Riapri il link dell&apos;email.</p>
      </main>
    )
  }

  return (
    <main className={styles.pagina}>
      <h1>Nuova password</h1>
      {fatto ? (
        <>
          <p role="status" className={styles.successo}>
            Password cambiata! Per sicurezza sei stato disconnesso da tutti i dispositivi.
          </p>
          <p className={styles.link}>
            <Link to="/accedi">Accedi con la nuova password</Link>
          </p>
        </>
      ) : (
        <form onSubmit={invia} className={styles.modulo}>
          {errore && (
            <p role="alert" className={styles.erroreGenerale}>
              {errore}
            </p>
          )}
          <Campo
            etichetta="Nuova password"
            tipo="password"
            valore={password}
            onChange={setPassword}
            aiuto="Almeno 8 caratteri, non troppo facile da indovinare."
            autoComplete="new-password"
            minLength={8}
            required
          />
          <Pulsante type="submit" disabled={invioInCorso}>
            {invioInCorso ? 'Salvataggio…' : 'Salva la nuova password'}
          </Pulsante>
        </form>
      )}
    </main>
  )
}
