import { useEffect, useId, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import * as api from '../../api/auth.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import Avatar from '../Avatar/Avatar.jsx'
import InterruttoreTema from '../InterruttoreTema/InterruttoreTema.jsx'
import styles from './MenuAccount.module.css'

const MASSIMO_ACCOUNT = 5

// In alto a destra: la tua foto (o l'iniziale). Cliccandola si apre il menu con le tue pagine, il cambio
// account (stile Instagram) e l'uscita.
export default function MenuAccount({ utente, onEsci, onEsciDaQuesto, onCambiaAccount }) {
  const { pathname } = useLocation()
  const idMenu = useId()
  const radice = useRef(null)
  const bottone = useRef(null)
  const [apertoSu, setApertoSu] = useState(null) // la pagina in cui è stato aperto: cambiando pagina si chiude
  const aperto = apertoSu === pathname
  const chiudi = () => setApertoSu(null)
  const [cambioInCorso, setCambioInCorso] = useState(null)

  // Gli account con cui questo browser ha fatto login; il pallino segnala avvisi nuovi sugli altri
  const { data: collegati = [] } = useQuery({
    queryKey: ['accountCollegati'],
    queryFn: api.accountCollegati,
    refetchInterval: 60_000,
    refetchOnWindowFocus: true,
  })
  const altri = collegati.filter((a) => !a.attivo)
  const avvisiAltrove = altri.some((a) => a.avvisiNonLetti > 0)

  async function passaA(account) {
    setCambioInCorso(account.id)
    try {
      await onCambiaAccount(account.id)
    } catch (e) {
      setCambioInCorso(null)
      mostraMessaggio(e.message)
    }
  }

  // Si chiude anche cliccando fuori o premendo Esc
  useEffect(() => {
    if (!aperto) return
    function fuori(e) {
      if (!radice.current.contains(e.target)) setApertoSu(null)
    }
    function tasto(e) {
      if (e.key !== 'Escape') return
      setApertoSu(null)
      bottone.current.focus()
    }
    document.addEventListener('pointerdown', fuori)
    document.addEventListener('keydown', tasto)
    return () => {
      document.removeEventListener('pointerdown', fuori)
      document.removeEventListener('keydown', tasto)
    }
  }, [aperto])

  return (
    <div
      ref={radice}
      className={styles.radice}
      // Uscendo dal menu con il tasto Tab, si chiude
      onBlur={(e) => e.relatedTarget && !e.currentTarget.contains(e.relatedTarget) && chiudi()}
    >
      <button
        ref={bottone}
        type="button"
        className={styles.bottone}
        aria-label={`Il tuo account, @${utente.username}${avvisiAltrove ? ' (avvisi nuovi su un altro account)' : ''}`}
        aria-expanded={aperto}
        aria-controls={idMenu}
        onClick={() => setApertoSu(aperto ? null : pathname)}
      >
        <span className={styles.foto}>
          <Avatar foto={utente.foto} nome={utente.nome || utente.username} dimensione={40} />
          {avvisiAltrove && <span className={styles.pallino} aria-hidden="true" />}
        </span>
        <svg viewBox="0 0 12 8" width="12" height="8" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="m1 1.5 5 5 5-5" />
        </svg>
      </button>
      <div id={idMenu} className={styles.menu} hidden={!aperto}>
        <Link to={`/@${utente.username}`} className={styles.chi} onClick={chiudi}>
          <strong>{utente.nome || utente.username}</strong>
          <span>@{utente.username}</span>
        </Link>
        <Link to={`/@${utente.username}`} onClick={chiudi}>
          Il mio profilo
        </Link>
        <Link to="/i-miei-eventi" onClick={chiudi}>
          I miei eventi
        </Link>
        <Link to="/preferiti" onClick={chiudi}>
          Preferiti
        </Link>
        {utente.ruolo === 'ADMIN' && (
          <Link to="/admin" onClick={chiudi}>
            Dashboard admin
          </Link>
        )}
        <Link to="/impostazioni" onClick={chiudi}>
          Impostazioni
        </Link>
        <div className={styles.cambio} role="group" aria-label="Cambia account">
          {altri.map((a) => (
            <button
              key={a.id}
              type="button"
              className={styles.altro}
              disabled={cambioInCorso !== null}
              onClick={() => passaA(a)}
            >
              <span className={styles.foto}>
                <Avatar foto={a.foto} dimensione={32} />
                {a.avvisiNonLetti > 0 && <span className={styles.pallino} aria-hidden="true" />}
              </span>
              <span className={styles.nomeAltro}>
                <strong>{a.nome || a.username || 'Account da completare'}</strong>
                <span>
                  {cambioInCorso === a.id
                    ? 'Cambio in corso…'
                    : a.avvisiNonLetti > 0
                      ? `${a.avvisiNonLetti} ${a.avvisiNonLetti === 1 ? 'avviso nuovo' : 'avvisi nuovi'}`
                      : a.username
                        ? `@${a.username}`
                        : ''}
                </span>
              </span>
            </button>
          ))}
          {collegati.length < MASSIMO_ACCOUNT && (
            <Link to="/accedi?aggiungi=1" className={styles.aggiungi} onClick={chiudi}>
              <span className={styles.piu} aria-hidden="true">
                +
              </span>
              Aggiungi un account
            </Link>
          )}
        </div>
        {/* Sul telefono il tema sta qui (nell'intestazione non c'è posto) */}
        <div className={styles.tema}>
          <span>Tema chiaro</span>
          <InterruttoreTema />
        </div>
        {altri.length > 0 ? (
          <>
            <button type="button" className={styles.esci} onClick={onEsciDaQuesto}>
              Esci da @{utente.username}
            </button>
            <button type="button" className={styles.esciTutti} onClick={onEsci}>
              Esci da tutti gli account
            </button>
          </>
        ) : (
          <button type="button" className={styles.esci} onClick={onEsci}>
            Esci
          </button>
        )}
      </div>
    </div>
  )
}
