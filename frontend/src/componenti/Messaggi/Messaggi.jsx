import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { EVENTO_MESSAGGIO } from '../../utilita/messaggi.js'
import styles from './Messaggi.module.css'

// Il messaggio breve che compare in basso per qualche secondo e poi sparisce da solo.
export default function Messaggi() {
  const [messaggio, setMessaggio] = useState(null) // { testo, chiave }

  useEffect(() => {
    let timer
    function arriva(e) {
      clearTimeout(timer)
      setMessaggio({ ...e.detail, chiave: Date.now() })
      // Con un collegamento resta un po' di più, per dare il tempo di toccarlo
      timer = setTimeout(() => setMessaggio(null), e.detail.link ? 5000 : 3000)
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
          {messaggio.link && (
            <>
              {' · '}
              <Link to={messaggio.link.a} className={styles.link} onClick={() => setMessaggio(null)}>
                {messaggio.link.testo}
              </Link>
            </>
          )}
        </p>
      )}
    </div>
  )
}
