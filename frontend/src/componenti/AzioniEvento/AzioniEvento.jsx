import { useState } from 'react'
import { linkGoogleCalendar, scaricaIcs } from '../../utilita/calendario.js'
import { messaggioCondivisione } from '../../utilita/condivisione.js'
import styles from './AzioniEvento.module.css'

// "Aggiungi al calendario" e "Condividi", sotto i numeri dell'evento.
export default function AzioniEvento({ evento, finito = false }) {
  const [copiato, setCopiato] = useState(false)
  const pagina = `${window.location.origin}/eventi/${evento.id}`
  // Il link da condividere passa da /condividi/ID: è la paginetta con titolo e foto per l'anteprima, poi porta all'evento
  const linkCondiviso = `${window.location.origin}/condividi/${evento.id}`
  // Il messaggio con data, luogo, prezzo e un pezzo di descrizione (il link è già dentro, in fondo)
  const messaggio = messaggioCondivisione(evento, linkCondiviso)
  // Per WhatsApp usiamo api.whatsapp.com/send e non wa.me: il rimando di wa.me rovina le emoji (diventano �)

  async function copia() {
    try {
      await navigator.clipboard.writeText(linkCondiviso)
      setCopiato(true)
      setTimeout(() => setCopiato(false), 2500)
    } catch {
      window.prompt('Copia il link:', linkCondiviso)
    }
  }

  const chiudiMenu = (e) => e.currentTarget.closest('details')?.removeAttribute('open')

  return (
    <div className={styles.azioni}>
      {/* A evento finito non serve più metterlo in calendario */}
      {!finito && (
        <details className={styles.menu}>
          <summary>Aggiungi al calendario</summary>
          <ul>
            <li>
              <a href={linkGoogleCalendar(evento, pagina)} target="_blank" rel="noopener noreferrer" onClick={chiudiMenu}>
                Google Calendar
              </a>
            </li>
            <li>
              <button
                type="button"
                className={styles.voce}
                onClick={(e) => {
                  scaricaIcs(evento, pagina)
                  chiudiMenu(e)
                }}
              >
                Apple, Outlook e altri (file .ics)
              </button>
            </li>
          </ul>
        </details>
      )}
      <details className={styles.menu}>
        <summary>Condividi</summary>
        <ul>
          <li>
            <a
              href={`https://api.whatsapp.com/send?text=${encodeURIComponent(messaggio)}`}
              target="_blank"
              rel="noopener noreferrer"
              onClick={chiudiMenu}
            >
              WhatsApp
            </a>
          </li>
          <li>
            <button type="button" className={styles.voce} onClick={copia}>
              Copia il link
            </button>
          </li>
          {typeof navigator.share === 'function' && (
            <li>
              <button
                type="button"
                className={styles.voce}
                onClick={(e) => {
                  // Il link è già nel testo: passarlo anche come url lo farebbe comparire due volte in molte app
                  navigator.share({ title: evento.titolo, text: messaggio }).catch(() => {})
                  chiudiMenu(e)
                }}
              >
                Altre app…
              </button>
            </li>
          )}
        </ul>
        <p role="status" className={styles.copiato}>
          {copiato ? 'Link copiato!' : ''}
        </p>
      </details>
    </div>
  )
}
