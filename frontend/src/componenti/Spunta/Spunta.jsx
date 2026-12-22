import styles from './Spunta.module.css'

// La spunta accanto al nome di un organizzatore verificato dall'admin.
export default function Spunta({ verificato }) {
  if (!verificato) return null
  return (
    <span className={styles.spunta} title="Organizzatore verificato">
      <svg viewBox="0 0 24 24" width="1em" height="1em" aria-hidden="true">
        <circle cx="12" cy="12" r="11" fill="currentColor" />
        <path d="m7 12.5 3.2 3.2L17 9" fill="none" stroke="var(--su-accento)" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      <span className={styles.nascosto}>organizzatore verificato</span>
    </span>
  )
}
