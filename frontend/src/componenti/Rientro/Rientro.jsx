import { useState } from 'react'
import { Link } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import Campo from '../Campo/Campo.jsx'
import Finestra from '../Finestra/Finestra.jsx'
import stiliModulo from '../Modulo/Modulo.module.css'
import Pulsante from '../Pulsante/Pulsante.jsx'
import PulsanteGoogle from '../PulsanteGoogle/PulsanteGoogle.jsx'
import styles from './Rientro.module.css'

// L'accesso è scaduto mentre si stava usando il sito: si rientra da qui, senza perdere quello che si stava scrivendo.
export default function Rientro() {
  const { utente, rientroAperto, rimandaRientro } = useAutenticazione()
  return (
    <Finestra aperta={rientroAperto} onChiudi={() => rientroAperto && rimandaRientro()} titolo="Il tuo accesso è scaduto">
      {rientroAperto && <Modulo utente={utente} />}
    </Finestra>
  )
}

function Modulo({ utente }) {
  const { accedi, continuaDaFuori } = useAutenticazione()
  const ritorno = useRitorno()
  const [password, setPassword] = useState('')
  const [errore, setErrore] = useState(null)
  const [invio, setInvio] = useState(false)

  async function rientra(evento) {
    evento.preventDefault()
    evento.stopPropagation()
    setErrore(null)
    setInvio(true)
    try {
      await accedi(utente.username, password)
      mostraMessaggio('Bentornato: puoi riprendere da dove eri')
    } catch (e) {
      setErrore(e.codice === 'CREDENZIALI_NON_VALIDE' ? 'La password non è corretta' : e.message)
      setInvio(false)
    }
  }

  return (
    <div className={styles.rientro}>
      <p>
        Rientra come <strong>@{utente.username}</strong> per continuare. Quello che stavi scrivendo è ancora qui.
      </p>
      {utente.haPassword && (
        <form onSubmit={rientra} className={stiliModulo.modulo}>
          <input type="text" name="username" autoComplete="username" value={utente.username} readOnly hidden />
          <Campo etichetta="Password" tipo="password" valore={password} onChange={setPassword} errore={errore} autoComplete="current-password" autoFocus required />
          <Pulsante type="submit" disabled={invio || password === ''}>
            {invio ? 'Accesso in corso…' : 'Rientra'}
          </Pulsante>
        </form>
      )}
      <PulsanteGoogle resta />
      <p className={styles.altro}>
        <Link to="/password-dimenticata" state={ritorno} onClick={continuaDaFuori}>
          Password dimenticata?
        </Link>
        <button type="button" onClick={continuaDaFuori}>
          Continua senza accesso
        </button>
      </p>
    </div>
  )
}
