import { Link } from 'react-router'
import styles from './NonTrovata.module.css'

// Si vede quando l'indirizzo non corrisponde a nessuna pagina.
export default function NonTrovata() {
  return (
    <main className={styles.pagina}>
      <h1>Pagina non trovata</h1>
      <p>
        <Link to="/">Torna alla home</Link>
      </p>
    </main>
  )
}
