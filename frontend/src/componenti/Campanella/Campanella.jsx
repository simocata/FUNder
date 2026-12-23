import { useEffect, useId, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import * as api from '../../api/avvisi.js'
import { tempoFa } from '../../utilita/date.js'
import styles from './Campanella.module.css'

// La campanella: gli avvisi (nuovo evento da chi segui, evento cambiato, promemoria, messaggi...).
// Si aggiorna da sola ogni minuto; aprendola, gli avvisi diventano "letti".
export default function Campanella() {
  const { pathname } = useLocation()
  const client = useQueryClient()
  const idPannello = useId()
  const radice = useRef(null)
  const [apertaSu, setApertaSu] = useState(null)
  const aperta = apertaSu === pathname

  const { data } = useQuery({
    queryKey: ['campanella'],
    queryFn: api.campanella,
    refetchInterval: 60_000,
    refetchOnWindowFocus: true,
  })
  const nonLette = data?.nonLette ?? 0

  useEffect(() => {
    if (!aperta) return
    function fuori(e) {
      if (!radice.current.contains(e.target)) setApertaSu(null)
    }
    function tasto(e) {
      if (e.key === 'Escape') setApertaSu(null)
    }
    document.addEventListener('pointerdown', fuori)
    document.addEventListener('keydown', tasto)
    return () => {
      document.removeEventListener('pointerdown', fuori)
      document.removeEventListener('keydown', tasto)
    }
  }, [aperta])

  async function apri() {
    if (aperta) {
      setApertaSu(null)
      return
    }
    setApertaSu(pathname)
    if (nonLette > 0) {
      try {
        await api.segnaLette()
        // Il pallino sparisce, ma nell'elenco si vede ancora quali erano nuovi fino alla prossima apertura
        client.setQueryData(['campanella'], (vecchi) => (vecchi ? { ...vecchi, nonLette: 0 } : vecchi))
      } catch {
        // non è grave: resteranno da leggere
      }
    }
  }

  return (
    <div ref={radice} className={styles.radice}>
      <button
        type="button"
        className={styles.bottone}
        aria-label={nonLette > 0 ? `Avvisi: ${nonLette} da leggere` : 'Avvisi'}
        aria-expanded={aperta}
        aria-controls={idPannello}
        onClick={apri}
      >
        <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
          <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
        </svg>
        {nonLette > 0 && <span className={styles.pallino}>{nonLette > 9 ? '9+' : nonLette}</span>}
      </button>
      <div id={idPannello} className={styles.pannello} hidden={!aperta}>
        <h2 className={styles.titolo}>Avvisi</h2>
        {!data?.elenco.length ? (
          <p className={styles.vuoto}>
            Qui troverai i nuovi eventi dei profili di cui hai attivato gli avvisi, i promemoria e i cambiamenti
            degli eventi con la 🔔 accesa.
          </p>
        ) : (
          <ul className={styles.elenco}>
            {data.elenco.map((n) => {
              const contenuto = (
                <>
                  <span>{n.testo}</span>
                  <time dateTime={n.creatoIl}>{tempoFa(n.creatoIl)}</time>
                </>
              )
              return (
                <li key={n.id} className={n.letta ? undefined : styles.nuova}>
                  {n.link ? (
                    <Link to={n.link} onClick={() => setApertaSu(null)}>
                      {contenuto}
                    </Link>
                  ) : (
                    <div>{contenuto}</div>
                  )}
                </li>
              )
            })}
          </ul>
        )}
        <Link to="/impostazioni#avvisi" className={styles.scelte} onClick={() => setApertaSu(null)}>
          Scegli quali email ricevere
        </Link>
      </div>
    </div>
  )
}
