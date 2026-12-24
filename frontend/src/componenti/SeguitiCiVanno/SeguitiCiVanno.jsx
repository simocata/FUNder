import Avatar from '../Avatar/Avatar.jsx'
import styles from './SeguitiCiVanno.module.css'
import { frase } from './useSeguitiCiVanno.js'

// La riga piccola con le facce, per le schede e la pagina dell'evento.
export default function SeguitiCiVanno({ persone, totale = persone.length, grande = false, finito = false }) {
  if (persone.length === 0) return null
  const dimensione = grande ? 30 : 22
  return (
    <p className={`${styles.riga} ${grande ? styles.grande : ''}`}>
      <span className={styles.facce} aria-hidden="true">
        {persone.slice(0, 3).map((p) => (
          <Avatar key={p.username} foto={p.foto} dimensione={dimensione} />
        ))}
      </span>
      <span>{frase(persone, totale, finito)}</span>
    </p>
  )
}
