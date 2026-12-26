import { useState } from 'react'
import { Link } from 'react-router'
import * as api from '../../api/auth.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useRitorno } from '../../utilita/useRitorno.js'
import { useTitolo } from '../../utilita/useTitolo.js'

export default function PasswordDimenticata() {
  useTitolo('Password dimenticata')
  const ritorno = useRitorno()
  const [email, setEmail] = useState('')
  const [messaggio, setMessaggio] = useState(null)
  const [errore, setErrore] = useState(null)
  const [invioInCorso, setInvioInCorso] = useState(false)

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      const risposta = await api.passwordDimenticata(email.trim())
      setMessaggio(risposta.messaggio) // è sempre lo stesso, che l'email esista o no
    } catch (e) {
      setErrore(e.message)
    } finally {
      setInvioInCorso(false)
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>Password dimenticata</h1>
      <p>Scrivi la tua email: ti mandiamo un link per scegliere una nuova password.</p>
      {messaggio ? (
        <p role="status" className={styles.successo}>
          {messaggio}
        </p>
      ) : (
        <form onSubmit={invia} className={styles.modulo}>
          {errore && (
            <p role="alert" className={styles.erroreGenerale}>
              {errore}
            </p>
          )}
          <Campo etichetta="Email" tipo="email" valore={email} onChange={setEmail} autoComplete="email" required />
          <Pulsante type="submit" disabled={invioInCorso}>
            {invioInCorso ? 'Invio in corso…' : 'Invia il link'}
          </Pulsante>
        </form>
      )}
      <p className={styles.link}>
        <Link to="/accedi" state={ritorno}>Torna ad Accedi</Link>
      </p>
    </main>
  )
}
