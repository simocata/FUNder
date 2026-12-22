import { useEffect, useRef } from 'react'
import styles from './Finestra.module.css'

// Una finestra sopra la pagina (il <dialog> del browser): si chiude con Esc, con la X o cliccando fuori.
export default function Finestra({ aperta, onChiudi, titolo, larga = false, scura = false, children }) {
  const dialogo = useRef(null)

  useEffect(() => {
    const d = dialogo.current
    if (aperta && !d.open) d.showModal()
    if (!aperta && d.open) d.close()
  }, [aperta])

  return (
    <dialog
      ref={dialogo}
      className={`${styles.finestra} ${larga ? styles.larga : ''} ${scura ? styles.scura : ''}`}
      aria-label={titolo}
      onClose={onChiudi}
      onClick={(e) => e.target === dialogo.current && onChiudi()}
    >
      <div className={styles.interno}>
        <div className={styles.testata}>
          {!scura && <h2>{titolo}</h2>}
          <button type="button" className={styles.chiudi} onClick={onChiudi} aria-label="Chiudi">
            ×
          </button>
        </div>
        {aperta && children}
      </div>
    </dialog>
  )
}
