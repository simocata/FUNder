import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// Segnaposto: il testo vero lo scriveremo più avanti (è un punto aperto dell'architettura).
export default function Termini() {
  useTitolo('Termini d’uso')
  return (
    <main className={styles.pagina}>
      <h1>Termini d'uso</h1>
      <p>Questa pagina è in preparazione.</p>
    </main>
  )
}
