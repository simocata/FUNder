import { useId, useState } from 'react'
import styles from './Campo.module.css'

// Un campo di un modulo: etichetta, casella, messaggio d'errore o d'aiuto.
export default function Campo({ etichetta, valore, onChange, errore, aiuto, tipo = 'text', ...resto }) {
  const id = useId()
  const idMessaggio = id + '-msg'
  const messaggio = errore || aiuto
  const [inChiaro, setInChiaro] = useState(false) // l'occhiolino delle password

  const casella = (
    <input
      id={id}
      type={tipo === 'password' && inChiaro ? 'text' : tipo}
      value={valore}
      onChange={(e) => onChange(e.target.value)}
      aria-invalid={errore ? 'true' : undefined}
      aria-describedby={messaggio ? idMessaggio : undefined}
      className={styles.casella}
      {...resto}
    />
  )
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
      ) : tipo === 'password' ? (
        <div className={styles.conOcchio}>
          {casella}
          <button
            type="button"
            className={styles.occhio}
            aria-label="Mostra la password"
            title={inChiaro ? 'Nascondi la password' : 'Mostra la password'}
            aria-pressed={inChiaro}
            onClick={() => setInChiaro(!inChiaro)}
          >
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
              <circle cx="12" cy="12" r="3" />
              {inChiaro && <path d="M4 4l16 16" />}
            </svg>
          </button>
        </div>
      ) : (
        casella
      )}
      {messaggio && (
        <p id={idMessaggio} role={errore ? 'alert' : undefined} className={errore ? styles.errore : styles.aiuto}>
          {messaggio}
        </p>
      )}
    </div>
  )
}
