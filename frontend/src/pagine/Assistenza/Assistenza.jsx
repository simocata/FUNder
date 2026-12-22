import { useState } from 'react'
import { post } from '../../api/client.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// "Scrivici": il messaggio finisce nella dashboard dell'admin, che risponde per email.
export default function Assistenza() {
  useTitolo('Assistenza')
  const { utente } = useAutenticazione()
  const [dati, setDati] = useState({ email: utente?.email ?? '', oggetto: '', testo: '' })
  const [errore, setErrore] = useState(null) // { campo, messaggio }
  const [stato, setStato] = useState('fermo') // fermo | invio | inviato
  const cambia = (campo) => (valore) => setDati((d) => ({ ...d, [campo]: valore }))
  const erroreDi = (campo) => (errore?.campo === campo ? errore.messaggio : undefined)

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setStato('invio')
    try {
      await post('/api/assistenza', dati)
      setStato('inviato')
    } catch (e) {
      setErrore({ campo: e.campo, messaggio: e.message })
      setStato('fermo')
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>Assistenza</h1>
      {stato === 'inviato' ? (
        <p role="status">
          Messaggio ricevuto. Ti risponderemo a <strong>{dati.email}</strong>.
        </p>
      ) : (
        <form onSubmit={invia} className={styles.modulo}>
          {errore && !errore.campo && (
            <p role="alert" className={styles.erroreGenerale}>
              {errore.messaggio}
            </p>
          )}
          <Campo etichetta="La tua email" tipo="email" valore={dati.email} onChange={cambia('email')} errore={erroreDi('email')} maxLength={254} required />
          <Campo etichetta="Oggetto" valore={dati.oggetto} onChange={cambia('oggetto')} errore={erroreDi('oggetto')} maxLength={120} required />
          <Campo etichetta="Messaggio" tipo="textarea" valore={dati.testo} onChange={cambia('testo')} errore={erroreDi('testo')} maxLength={3000} required />
          <Pulsante type="submit" disabled={stato === 'invio'}>
            {stato === 'invio' ? 'Invio…' : 'Invia'}
          </Pulsante>
        </form>
      )}
    </main>
  )
}
