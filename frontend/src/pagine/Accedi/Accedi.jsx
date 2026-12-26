import { useState } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import PulsanteGoogle from '../../componenti/PulsanteGoogle/PulsanteGoogle.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useRitorno } from '../../utilita/useRitorno.js'
import { useTitolo } from '../../utilita/useTitolo.js'

export default function Accedi() {
  const { utente, accedi } = useAutenticazione()
  const [parametri] = useSearchParams()
  // /accedi?aggiungi=1 dal menu dell'account: si entra con un secondo account senza uscire dal primo
  const aggiungi = parametri.get('aggiungi') === '1' && Boolean(utente)
  useTitolo(aggiungi ? 'Aggiungi un account' : 'Accedi')
  const navigate = useNavigate()
  const ritorno = useRitorno()
  const dopo = ritorno?.da ?? '/'
  const [identificativo, setIdentificativo] = useState('')
  const [password, setPassword] = useState('')
  const [errore, setErrore] = useState(null)
  const [invioInCorso, setInvioInCorso] = useState(false)

  // Chi è già dentro non ha bisogno di questa pagina (tranne per aggiungere un account)
  if (utente && !aggiungi) return <Navigate to={dopo} replace />

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      await accedi(identificativo, password, { aggiungi })
      // Con un account in più il sito riparte da zero, così non resta niente dell'account di prima
      if (aggiungi) window.location.assign('/')
      else navigate(dopo, { replace: true })
    } catch (e) {
      setErrore(e.message)
      setInvioInCorso(false)
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>{aggiungi ? 'Aggiungi un account' : 'Accedi'}</h1>
      {aggiungi && (
        <p className={styles.spiegazione}>
          Entra con un altro account (per esempio quello della tua associazione). Resterai dentro anche come @
          {utente.username}: potrai passare dall&apos;uno all&apos;altro dal menu in alto, senza password.
        </p>
      )}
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
      <PulsanteGoogle dopo={aggiungi ? '/' : dopo} aggiungi={aggiungi} />
      <p className={styles.link}>
        <Link to="/password-dimenticata" state={ritorno}>Password dimenticata?</Link>
      </p>
      {aggiungi ? (
        <p className={styles.link}>
          L&apos;account non c&apos;è ancora? <Link to="/registrati?aggiungi=1">Crealo</Link>
          {' · '}
          <Link to="/">Annulla</Link>
        </p>
      ) : (
        <p className={styles.link}>
          Non hai un account? <Link to="/registrati" state={ritorno}>Registrati</Link>
        </p>
      )}
    </main>
  )
}
