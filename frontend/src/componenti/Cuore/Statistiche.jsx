import { FORMA_CUORE } from './Cuore.jsx'
import styles from './Statistiche.module.css'

const icona = { viewBox: '0 0 24 24', width: 17, height: 17, fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true }

// Aperto a tutti o a posti limitati, quanti cuori, quante visite.
export default function Statistiche({ evento }) {
  return (
    <span className={styles.statistiche}>
      <span className={evento.postiLimitati ? styles.limitati : styles.aperto}>
        <svg {...icona}>
          <rect x="4.5" y="10.5" width="15" height="10" rx="2" />
          {/* Lucchetto chiuso o aperto */}
          <path d={evento.postiLimitati ? 'M8 10.500V7.500a4 4 0 0 1 8 0v3' : 'M8 10.500V7.500a4 4 0 0 1 7.800-1.300'} />
        </svg>
        {evento.postiLimitati ? 'Posti limitati' : 'Aperto a tutti'}
      </span>
      <span title="Quante persone hanno messo il cuore">
        <svg {...icona}>
          <path d={FORMA_CUORE} />
        </svg>
        {evento.cuori}
        <span className={styles.nascostoAgliOcchi}> cuori</span>
      </span>
      <span title="Quante volte è stato visto">
        <svg {...icona}>
          <path d="M2 12s3.6-7 10-7 10 7 10 7-3.600 7-10 7S2 12 2 12Z" />
          <circle cx="12" cy="12" r="3" />
        </svg>
        {evento.visite}
        <span className={styles.nascostoAgliOcchi}> visite</span>
      </span>
    </span>
  )
}
