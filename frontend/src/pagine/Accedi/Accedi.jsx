import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import PulsanteGoogle from '../../componenti/PulsanteGoogle/PulsanteGoogle.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

export default function Accedi() {
  useTitolo('Accedi')
  const { utente, accedi } = useAutenticazione()
  const navigate = useNavigate()
  const posizione = useLocation()
  const [identificativo, setIdentificativo] = useState('')
  const [password, setPassword] = useState('')
  const [errore, setErrore] = useState(null)
  const [invioInCorso, setInvioInCorso] = useState(false)

  // Chi è già dentro non ha bisogno di questa pagina
  if (utente) return <Navigate to="/" replace />

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      await accedi(identificativo, password)
      navigate(posizione.state?.da ?? '/', { replace: true })
    } catch (e) {
      setErrore(e.message)
      setInvioInCorso(false)
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>Accedi</h1>
      <form onSubmit={invia} className={styles.modulo}>
        {errore && (
          <p role="alert" className={styles.erroreGenerale}>
            {errore}
          </p>
        )}
        <Campo
          etichetta="Email o username"
          valore={identificativo}
          onChange={setIdentificativo}
          autoComplete="username"
          required
        />
        <Campo
          etichetta="Password"
          tipo="password"
          valore={password}
          onChange={setPassword}
          autoComplete="current-password"
          required
        />
        <Pulsante type="submit" disabled={invioInCorso}>
          {invioInCorso ? 'Accesso in corso…' : 'Accedi'}
        </Pulsante>
      </form>
      <PulsanteGoogle dopo={posizione.state?.da ?? '/'} />
      <p className={styles.link}>
        <Link to="/password-dimenticata">Password dimenticata?</Link>
      </p>
      <p className={styles.link}>
        Non hai un account? <Link to="/registrati">Registrati</Link>
      </p>
    </main>
  )
}
