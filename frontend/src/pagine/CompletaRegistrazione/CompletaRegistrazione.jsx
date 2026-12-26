import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Navigate, useNavigate } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useRitardo } from '../../utilita/useRitardo.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import { useTitolo } from '../../utilita/useTitolo.js'

const oggi = () => new Date().toLocaleDateString('sv-SE')

// L'ultimo passo per chi è entrato con Google: username, data di nascita, termini.
export default function CompletaRegistrazione() {
  useTitolo('Completa la registrazione')
  const { utente, caricamento, impostaUtente } = useAutenticazione()
  const navigate = useNavigate()
  const ritorno = useRitorno()
  const [dati, setDati] = useState({ username: '', dataNascita: '', accettoTermini: false })
  const [errore, setErrore] = useState(null)
  const [invioInCorso, setInvioInCorso] = useState(false)
  const cambia = (campo) => (valore) => setDati((d) => ({ ...d, [campo]: valore }))

  const usernameScritto = useRitardo(dati.username.trim())
  const controllo = useQuery({
    queryKey: ['username', usernameScritto],
    queryFn: () => api.usernameDisponibile(usernameScritto),
    enabled: usernameScritto.length >= 3,
    staleTime: 10_000,
  })
  const inAttesa = usernameScritto !== dati.username.trim() || controllo.isFetching
  let erroreUsername = errore?.campo === 'username' ? errore.messaggio : null
  let aiutoUsername = 'Da 3 a 30 caratteri: lettere minuscole, numeri, punto e trattino basso.'
  if (!erroreUsername && usernameScritto.length >= 3 && !inAttesa && controllo.data) {
    if (controllo.data.disponibile) aiutoUsername = '✓ Username disponibile'
    else erroreUsername = controllo.data.messaggio
  }
  const erroreDi = (campo) => (errore?.campo === campo ? errore.messaggio : null)

  if (caricamento) return null
  if (!utente) return <Navigate to="/accedi" replace />
  if (utente.registrazioneCompletata) return <Navigate to={ritorno?.da ?? '/'} replace />

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      impostaUtente(await api.completaRegistrazione({ ...dati, username: dati.username.trim() }))
      navigate(ritorno?.da ?? '/', { replace: true })
    } catch (e) {
      setErrore({ campo: e.campo, messaggio: e.message })
      setInvioInCorso(false)
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>Quasi fatto!</h1>
      <p>Hai scelto di entrare con Google ({utente.email}). Mancano ancora tre cose.</p>
      <form onSubmit={invia} className={styles.modulo}>
        {errore && !errore.campo && (
          <p role="alert" className={styles.erroreGenerale}>
            {errore.messaggio}
          </p>
        )}
        <Campo
          etichetta="Username"
          valore={dati.username}
          onChange={cambia('username')}
          errore={erroreUsername}
          aiuto={aiutoUsername}
          autoCapitalize="none"
          spellCheck={false}
          required
        />
        <Campo
          etichetta="Data di nascita"
          tipo="date"
          valore={dati.dataNascita}
          onChange={cambia('dataNascita')}
          errore={erroreDi('dataNascita')}
          aiuto="Non sarà mai visibile agli altri. Serve per l'età minima (14 anni)."
          max={oggi()}
          required
        />
        <label>
          <input type="checkbox" checked={dati.accettoTermini} onChange={(e) => cambia('accettoTermini')(e.target.checked)} />{' '}
          Accetto i <a href="/termini" target="_blank" rel="noreferrer">termini d&apos;uso</a> e l&apos;
          <a href="/privacy" target="_blank" rel="noreferrer">informativa privacy</a>
        </label>
        {erroreDi('accettoTermini') && <p role="alert">{erroreDi('accettoTermini')}</p>}
        <Pulsante type="submit" disabled={invioInCorso || !dati.accettoTermini}>
          {invioInCorso ? 'Salvo…' : 'Finisci la registrazione'}
        </Pulsante>
      </form>
    </main>
  )
}
