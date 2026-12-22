import { useEffect } from 'react'
import { Link, useRouteError } from 'react-router'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../NonTrovata/NonTrovata.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// Il "paracadute": se una pagina va in errore mentre si disegna, al posto di uno schermo bianco
// si vede questo messaggio. Il dettaglio tecnico finisce solo nella console del browser.
export default function ErrorePagina() {
  useTitolo('Qualcosa è andato storto')
  const errore = useRouteError()

  useEffect(() => {
    console.error(errore)
  }, [errore])

  return (
    <main className={styles.pagina} role="alert">
      <h1>Qualcosa è andato storto</h1>
      <p>Questa pagina non si è caricata bene. Ricaricala: di solito basta.</p>
      <p>
        <Pulsante type="button" onClick={() => window.location.reload()}>
          Ricarica la pagina
        </Pulsante>
      </p>
      <p>
        {/* Link "vero" (non di React Router): ricarica il sito da zero */}
        <a href="/">Torna alla home</a> · <Link to="/assistenza">Scrivi all&apos;assistenza</Link>
      </p>
    </main>
  )
}
