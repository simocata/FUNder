import { useEffect, useRef, useState } from 'react'
import SchedaEvento from '../SchedaEvento/SchedaEvento.jsx'
import styles from './RigaScorrevole.module.css'

// Una riga di schede che si scorre di lato: col dito sul telefono, con le frecce ‹ › sul computer.
export default function RigaScorrevole({ eventi }) {
  const riga = useRef(null)
  const [bordi, setBordi] = useState({ inizio: true, fine: true })

  // Le frecce compaiono solo se c'è qualcosa da quella parte
  useEffect(() => {
    const el = riga.current
    const aggiorna = () =>
      setBordi({ inizio: el.scrollLeft <= 4, fine: el.scrollLeft + el.clientWidth >= el.scrollWidth - 4 })
    aggiorna()
    el.addEventListener('scroll', aggiorna, { passive: true })
    window.addEventListener('resize', aggiorna)
    return () => {
      el.removeEventListener('scroll', aggiorna)
      window.removeEventListener('resize', aggiorna)
    }
  }, [eventi])

  const scorri = (verso) => riga.current.scrollBy({ left: verso * riga.current.clientWidth * 0.85, behavior: 'smooth' })

  return (
    <div className={styles.contenitore}>
      <ul ref={riga} className={styles.riga}>
        {eventi.map((evento) => (
          <SchedaEvento key={evento.id} evento={evento} />
        ))}
      </ul>
      {!bordi.inizio && (
        <button type="button" className={`${styles.freccia} ${styles.sinistra}`} onClick={() => scorri(-1)} aria-label="Eventi precedenti">
          ‹
        </button>
      )}
      {!bordi.fine && (
        <button type="button" className={`${styles.freccia} ${styles.destra}`} onClick={() => scorri(1)} aria-label="Altri eventi">
          ›
        </button>
      )}
    </div>
  )
}
