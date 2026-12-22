import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// Segnaposto: il testo vero lo scriveremo più avanti (è un punto aperto dell'architettura).
export default function Privacy() {
  useTitolo('Privacy')
  return (
    <main className={styles.pagina}>
      <h1>Informativa privacy</h1>
      <p>Questa pagina è in preparazione.</p>
    </main>
  )
}
