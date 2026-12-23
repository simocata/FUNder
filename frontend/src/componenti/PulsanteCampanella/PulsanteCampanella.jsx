import styles from './PulsanteCampanella.module.css'

// Il pulsante 🔔 da accendere e spegnere (profilo: avvisi sui nuovi eventi; evento: avvisi se cambia).
export default function PulsanteCampanella({ accesa, onCambia, occupato = false, testoAcceso, testoSpento, titolo }) {
  return (
    <button
      type="button"
      className={styles.pulsante}
      aria-pressed={accesa}
      title={titolo}
      disabled={occupato}
      onClick={() => onCambia(!accesa)}
    >
      <svg viewBox="0 0 24 24" width="18" height="18" fill={accesa ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
        <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
        {!accesa && <path d="M3 3l18 18" />}
      </svg>
      <span>{accesa ? testoAcceso : testoSpento}</span>
    </button>
  )
}
