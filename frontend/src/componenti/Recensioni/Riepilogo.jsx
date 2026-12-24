import Stelle from '../Stelle/Stelle.jsx'
import styles from './Recensioni.module.css'

// La media grande con le stelle, e sotto quante persone hanno dato 5, 4, 3, 2 e 1 stella.
export default function Riepilogo({ riepilogo }) {
  const { media, totale, conteggi } = riepilogo
  const massimo = Math.max(...conteggi)
  return (
    <div className={styles.riepilogo}>
      <div className={styles.media}>
        <strong>{media.toLocaleString('it-IT', { minimumFractionDigits: 1, maximumFractionDigits: 1 })}</strong>
        <Stelle valore={media} dimensione={18} />
        <span>{totale === 1 ? '1 recensione' : `${totale} recensioni`}</span>
      </div>
      <ul className={styles.barre} aria-label="Recensioni per numero di stelle">
        {[5, 4, 3, 2, 1].map((n) => (
          <li key={n}>
            <span>{n}</span>
            <span className={styles.barra}>
              <span style={{ width: massimo ? `${(conteggi[n - 1] / massimo) * 100}%` : 0 }} />
            </span>
            <span className={styles.quante}>{conteggi[n - 1]}</span>
          </li>
        ))}
      </ul>
    </div>
  )
}
