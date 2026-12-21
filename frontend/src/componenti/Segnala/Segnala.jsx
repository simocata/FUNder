import { useState } from 'react'
import { Link } from 'react-router'
import { post } from '../../api/client.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Pulsante from '../Pulsante/Pulsante.jsx'
import styles from './Segnala.module.css'

const MOTIVI = ['Informazioni sbagliate', 'Evento che non esiste', 'Contenuto offensivo', 'Truffa o spam', 'Altro']

// "Segnala questo evento": si apre un piccolo modulo, la segnalazione arriva nella dashboard dell'admin.
export default function Segnala({ idEvento }) {
  const { utente } = useAutenticazione()
  const [motivo, setMotivo] = useState('')
  const [dettagli, setDettagli] = useState('')
  const [messaggio, setMessaggio] = useState('')
  const [fatto, setFatto] = useState(false)
  const [invio, setInvio] = useState(false)

  async function segnala(e) {
    e.preventDefault()
    setMessaggio('')
    setInvio(true)
    try {
      await post(`/api/eventi/${idEvento}/segnalazioni`, { motivo, dettagli })
      setFatto(true)
    } catch (errore) {
      setMessaggio(errore.message)
    } finally {
      setInvio(false)
    }
  }

  return (
    <details className={styles.segnala}>
      <summary>Segnala questo evento</summary>
      {!utente ? (
        <p>
          <Link to="/accedi">Accedi</Link> per segnalare.
        </p>
      ) : fatto ? (
        <p role="status">Grazie: controlleremo la segnalazione.</p>
      ) : (
        <form onSubmit={segnala}>
          <label>
            Motivo
            <select value={motivo} onChange={(e) => setMotivo(e.target.value)} required>
              <option value="">Scegli…</option>
              {MOTIVI.map((m) => (
                <option key={m}>{m}</option>
              ))}
            </select>
          </label>
          <label>
            Dettagli (facoltativi)
            <textarea value={dettagli} onChange={(e) => setDettagli(e.target.value)} maxLength={1000} rows={3} />
          </label>
          {messaggio && <p role="alert">{messaggio}</p>}
          <Pulsante type="submit" variante="secondario" disabled={invio}>
            {invio ? 'Invio…' : 'Invia segnalazione'}
          </Pulsante>
        </form>
      )}
    </details>
  )
}
