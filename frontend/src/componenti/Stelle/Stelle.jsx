import styles from './Stelle.module.css'

// Cinque stelle in fila, piene fino al voto (arrotondato alla mezza stella più vicina). Solo da guardare.
export default function Stelle({ valore, dimensione = 16 }) {
  const arrotondato = Math.round(valore * 2) / 2
  return (
    <span className={styles.stelle} role="img" aria-label={`${valore.toLocaleString('it-IT')} su 5`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Stella key={n} riempimento={arrotondato >= n ? 1 : arrotondato >= n - 0.5 ? 0.5 : 0} dimensione={dimensione} />
      ))}
    </span>
  )
}

export function Stella({ riempimento = 1, dimensione = 16 }) {
  const id = `mezza-${dimensione}`
  return (
    <svg width={dimensione} height={dimensione} viewBox="0 0 24 24" aria-hidden="true" className={styles.stella}>
      {riempimento === 0.5 && (
        <defs>
          <linearGradient id={id}>
            <stop offset="50%" stopColor="currentColor" />
            <stop offset="50%" stopColor="transparent" />
          </linearGradient>
        </defs>
      )}
      <path
        d="M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z"
        fill={riempimento === 1 ? 'currentColor' : riempimento === 0.5 ? `url(#${id})` : 'none'}
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}
