import { useState } from 'react'
import * as api from '../../api/eventi.js'
import styles from './MessaggioIscritti.module.css'

// Per chi organizza: un messaggio a chi si è iscritto o ha detto «Ci vado» (arriva nella campanella e per email).
export default function MessaggioIscritti({ evento }) {
  const [testo, setTesto] = useState('')
  const [stato, setStato] = useState({ tipo: 'fermo', messaggio: '' }) // fermo | invio | ok | errore

  if (!evento.iscrizioniAperte && !evento.chiediPartecipazione) return null

  async function invia(e) {
    e.preventDefault()
    if (!testo.trim()) return
    setStato({ tipo: 'invio', messaggio: '' })
    try {
      const { destinatari } = await api.messaggioAgliIscritti(evento.id, testo.trim())
      setTesto('')
      setStato({
        tipo: 'ok',
        messaggio:
          destinatari === 0
            ? 'Per ora non c’è nessuno a cui mandarlo.'
            : `Inviato a ${destinatari} ${destinatari === 1 ? 'persona' : 'persone'}.`,
      })
    } catch (errore) {
      setStato({ tipo: 'errore', messaggio: errore.message })
    }
  }

  return (
    <details className={styles.messaggio}>
      <summary>Scrivi a chi partecipa</summary>
      <form onSubmit={invia}>
        <label>
          <span>Il messaggio arriva nella campanella e per email a iscritti e a chi ha detto «Ci vado».</span>
          <textarea
            value={testo}
            onChange={(e) => setTesto(e.target.value)}
            maxLength={1000}
            rows={4}
            placeholder="Es. Ci spostiamo al coperto, stesso orario!"
          />
        </label>
        <div className={styles.fondo}>
          <small>{testo.length}/1000</small>
          <button type="submit" className={styles.invia} disabled={stato.tipo === 'invio' || !testo.trim()}>
            {stato.tipo === 'invio' ? 'Invio…' : 'Invia il messaggio'}
          </button>
        </div>
        {stato.messaggio && (
          <p role={stato.tipo === 'errore' ? 'alert' : 'status'} className={stato.tipo === 'errore' ? styles.errore : styles.ok}>
            {stato.messaggio}
          </p>
        )}
      </form>
    </details>
  )
}
