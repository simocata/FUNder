import styles from './PulsanteCampanella.module.css'

// Il pulsante 🔔 da accendere e spegnere (profilo: avvisi sui nuovi eventi; evento: avvisi se cambia).
// Solo l'icona: piena = accesa, barrata = spenta. Il nome per i lettori di schermo sta in etichetta.
export default function PulsanteCampanella({ accesa, onCambia, occupato = false, etichetta }) {
  return (
    <button
      type="button"
      className={styles.pulsante}
      aria-pressed={accesa}
      aria-label={etichetta}
      title={accesa ? `${etichetta}: accesa` : `${etichetta}: spenta`}
      disabled={occupato}
      onClick={() => onCambia(!accesa)}
    >
      <svg viewBox="0 0 24 24" width="20" height="20" fill={accesa ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
        <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
        {!accesa && <path d="M3 3l18 18" />}
      </svg>
    </button>
  )
}
