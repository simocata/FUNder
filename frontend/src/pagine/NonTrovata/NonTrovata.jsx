import { Link } from 'react-router'
import styles from './NonTrovata.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// Si vede quando l'indirizzo non corrisponde a nessuna pagina.
export default function NonTrovata() {
  useTitolo('Pagina non trovata')
  return (
    <main className={styles.pagina}>
      <h1>Pagina non trovata</h1>
      <p>
        <Link to="/">Torna alla home</Link>
      </p>
    </main>
  )
}
