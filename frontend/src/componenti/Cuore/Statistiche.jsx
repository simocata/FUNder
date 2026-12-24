import { FORMA_CUORE } from './Cuore.jsx'
import styles from './Statistiche.module.css'

const icona = { viewBox: '0 0 24 24', width: 17, height: 17, fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true }

// Aperto a tutti o a posti limitati, quanti cuori, quante persone ci vanno.
export default function Statistiche({ evento, finito = false }) {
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
      {/* Le visite interessano chi organizza (le vede nella sua dashboard); a chi cerca serve sapere chi ci va */}
      {evento.ciVanno > 0 && (
        <span title={finito ? "Quante persone c'erano" : 'Quante persone ci vanno'} className={styles.ciVanno}>
          <svg {...icona}>
            <circle cx="9" cy="8" r="3.5" />
            <path d="M2.5 20a6.500 6.500 0 0 1 13 0" />
            <path d="M16 4.600a3.500 3.500 0 0 1 0 6.800M18.500 14.500A6.500 6.500 0 0 1 21.500 20" />
          </svg>
          {evento.ciVanno}
          <span className={styles.nascostoAgliOcchi}>{finito ? " c'erano" : ' ci vanno'}</span>
        </span>
      )}
    </span>
  )
}
