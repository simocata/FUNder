import { useEffect, useState } from 'react'
import styles from './InterruttoreTema.module.css'

// Scuro (di partenza) o chiaro. La scelta resta in questo browser; index.html la applica subito,
// prima che la pagina si veda, così non lampeggia il tema sbagliato.
export default function InterruttoreTema() {
  const [chiaro, setChiaro] = useState(() => document.documentElement.dataset.tema === 'chiaro')

  // Gli interruttori sono più d'uno (intestazione, menu, fondo pagina): restano tutti allineati
  useEffect(() => {
    const allinea = () => setChiaro(document.documentElement.dataset.tema === 'chiaro')
    window.addEventListener('funder:tema', allinea)
    return () => window.removeEventListener('funder:tema', allinea)
  }, [])

  function cambia() {
    const nuovo = !chiaro
    setChiaro(nuovo)
    document.documentElement.dataset.tema = nuovo ? 'chiaro' : 'scuro'
    window.dispatchEvent(new Event('funder:tema'))
    try {
      localStorage.setItem('tema', nuovo ? 'chiaro' : 'scuro')
    } catch {
      // memoria del browser bloccata: il tema vale solo finché la pagina resta aperta
    }
  }

  return (
    <button type="button" role="switch" aria-checked={chiaro} aria-label="Tema chiaro" title="Tema chiaro" className={styles.interruttore} onClick={cambia}>
      <span className={styles.binario}>
        <span className={styles.pomello}>{chiaro ? '☀' : '☾'}</span>
      </span>
    </button>
  )
}
