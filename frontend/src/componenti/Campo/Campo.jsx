import { useId } from 'react'
import styles from './Campo.module.css'

// Un campo di un modulo: etichetta, casella, messaggio d'errore o d'aiuto.
export default function Campo({ etichetta, valore, onChange, errore, aiuto, tipo = 'text', ...resto }) {
  const id = useId()
  const idMessaggio = id + '-msg'
  const messaggio = errore || aiuto
  return (
    <div className={styles.campo}>
      <label htmlFor={id} className={styles.etichetta}>
        {etichetta}
      </label>
      {tipo === 'textarea' ? (
        <textarea
          id={id}
          rows={5}
          value={valore}
          onChange={(e) => onChange(e.target.value)}
          aria-invalid={errore ? 'true' : undefined}
          aria-describedby={messaggio ? idMessaggio : undefined}
          className={styles.casella}
          {...resto}
        />
      ) : (
        <input
          id={id}
          type={tipo}
          value={valore}
          onChange={(e) => onChange(e.target.value)}
          aria-invalid={errore ? 'true' : undefined}
          aria-describedby={messaggio ? idMessaggio : undefined}
          className={styles.casella}
          {...resto}
        />
      )}
      {messaggio && (
        <p id={idMessaggio} role={errore ? 'alert' : undefined} className={errore ? styles.errore : styles.aiuto}>
          {messaggio}
        </p>
      )}
    </div>
  )
}
