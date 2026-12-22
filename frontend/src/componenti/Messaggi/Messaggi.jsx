import { useEffect, useState } from 'react'
import { EVENTO_MESSAGGIO } from '../../utilita/messaggi.js'
import styles from './Messaggi.module.css'

// Il messaggio breve che compare in basso per qualche secondo e poi sparisce da solo.
export default function Messaggi() {
  const [messaggio, setMessaggio] = useState(null) // { testo, chiave }

  useEffect(() => {
    let timer
    function arriva(e) {
      clearTimeout(timer)
      setMessaggio({ testo: e.detail, chiave: Date.now() })
      timer = setTimeout(() => setMessaggio(null), 3000)
    }
    window.addEventListener(EVENTO_MESSAGGIO, arriva)
    return () => {
      window.removeEventListener(EVENTO_MESSAGGIO, arriva)
      clearTimeout(timer)
    }
  }, [])

  return (
    <div className={styles.contenitore} role="status" aria-live="polite">
      {messaggio && (
        <p key={messaggio.chiave} className={styles.messaggio}>
          {messaggio.testo}
        </p>
      )}
    </div>
  )
}
