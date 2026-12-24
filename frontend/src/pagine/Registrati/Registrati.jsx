import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, Navigate, useSearchParams } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import PulsanteGoogle from '../../componenti/PulsanteGoogle/PulsanteGoogle.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useRitardo } from '../../utilita/useRitardo.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import { useTitolo } from '../../utilita/useTitolo.js'

// Data di oggi (del fuso orario di chi usa il sito) nel formato "2026-12-14": nessuno può essere nato nel futuro
const oggi = () => new Date().toLocaleDateString('sv-SE')

export default function Registrati() {
  const { utente, accedi } = useAutenticazione()
  const [parametri] = useSearchParams()
  // /registrati?aggiungi=1 da «Aggiungi un account»: si crea un secondo account (es. dell'associazione)
  // e lo si collega a quello con cui si è già dentro
  const [aggiungi] = useState(() => parametri.get('aggiungi') === '1' && Boolean(utente))
  useTitolo(aggiungi ? 'Crea un altro account' : 'Registrati')
  const ritorno = useRitorno()
  const [dati, setDati] = useState({ email: '', password: '', username: '', dataNascita: '', accettoTermini: false })
  const [errore, setErrore] = useState(null) // { campo, messaggio }
  const [invioInCorso, setInvioInCorso] = useState(false)
  const [registrato, setRegistrato] = useState(false)

  const cambia = (campo) => (valore) => setDati((d) => ({ ...d, [campo]: valore }))

  // Controllo dello username mentre si scrive (con un po' di ritardo, a partire da 3 lettere)
  const usernameScritto = useRitardo(dati.username.trim())
  const controlloUsername = useQuery({
    queryKey: ['username', usernameScritto],
    queryFn: () => api.usernameDisponibile(usernameScritto),
    enabled: usernameScritto.length >= 3,
    staleTime: 10_000,
  })
  const inAttesa = usernameScritto !== dati.username.trim() || controlloUsername.isFetching
  let erroreUsername = errore?.campo === 'username' ? errore.messaggio : null
  let aiutoUsername = 'Da 3 a 30 caratteri: lettere minuscole, numeri, punto e trattino basso.'
  if (!erroreUsername && usernameScritto.length >= 3 && !inAttesa && controlloUsername.data) {
    if (controlloUsername.data.disponibile) aiutoUsername = '✓ Username disponibile'
    else erroreUsername = controlloUsername.data.messaggio
  }

  const erroreDi = (campo) => (errore?.campo === campo ? errore.messaggio : null)

  // Se la registrazione è fatta, la persona resta dentro: l'email la conferma quando vuole
  if (utente && !registrato && !aggiungi) return <Navigate to={ritorno?.da ?? '/'} replace />

  async function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    setInvioInCorso(true)
    try {
      await api.registrati({ ...dati, email: dati.email.trim(), username: dati.username.trim() })
      setRegistrato(true)
      await accedi(dati.email.trim(), dati.password, { aggiungi })
    } catch (e) {
      setErrore({ campo: e.campo, messaggio: e.message })
      setInvioInCorso(false)
    }
  }

  if (registrato) {
    return (
      <main className={styles.pagina}>
        <h1>Benvenuto su FUNder!</h1>
        <p className={styles.successo}>
          Ti abbiamo scritto a <strong>{dati.email.trim()}</strong>. Apri il link nell&apos;email per confermare il tuo
          indirizzo: ti serve per pubblicare eventi e per iscriverti.
        </p>
        <p className={styles.link}>
          {/* Con un account in più il sito riparte da zero (niente dati dell'account di prima) */}
          {aggiungi ? (
            <a href="/">Vai alla home</a>
          ) : (
            <Link to={ritorno?.da ?? '/'}>{ritorno && ritorno.da !== '/' ? 'Torna dov’eri' : 'Vai alla home'}</Link>
          )}
        </p>
      </main>
    )
  }

  // Un errore non legato a un campo del modulo si mostra in alto
  const campiNoti = ['email', 'password', 'username', 'dataNascita', 'accettoTermini']
  const erroreGenerale = errore && !campiNoti.includes(errore.campo) ? errore.messaggio : null

  return (
    <main className={styles.pagina}>
      <h1>{aggiungi ? 'Crea un altro account' : 'Registrati'}</h1>
      {aggiungi && (
        <p className={styles.spiegazione}>
          Per esempio quello della tua associazione, con un&apos;email diversa. Resterai dentro anche come @
          {utente?.username}: dal menu in alto passerai dall&apos;uno all&apos;altro.
        </p>
      )}
      <form onSubmit={invia} className={styles.modulo}>
        {erroreGenerale && (
          <p role="alert" className={styles.erroreGenerale}>
            {erroreGenerale}
          </p>
        )}
        <Campo
          etichetta="Email"
          tipo="email"
          valore={dati.email}
          onChange={cambia('email')}
          errore={erroreDi('email')}
          autoComplete="email"
          required
        />
        <Campo
          etichetta="Password"
          tipo="password"
          valore={dati.password}
          onChange={cambia('password')}
          errore={erroreDi('password')}
          aiuto="Almeno 8 caratteri, non troppo facile da indovinare."
          autoComplete="new-password"
          minLength={8}
          required
        />
        <Campo
          etichetta="Username"
          valore={dati.username}
          onChange={cambia('username')}
          errore={erroreUsername}
          aiuto={aiutoUsername}
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          required
        />
        <Campo
          etichetta="Data di nascita"
          tipo="date"
          valore={dati.dataNascita}
          onChange={cambia('dataNascita')}
          errore={erroreDi('dataNascita')}
          aiuto="Non sarà mai visibile agli altri. Serve per l'età minima (14 anni)."
          max={oggi()}
          required
        />
        <div className={styles.casellaSpunta}>
          <input
            id="termini"
            type="checkbox"
            checked={dati.accettoTermini}
            onChange={(e) => cambia('accettoTermini')(e.target.checked)}
            required
          />
          <label htmlFor="termini">
            {/* In una scheda nuova: così quello che si è già scritto non si perde */}
            Accetto i{' '}
            <a href="/termini" target="_blank" rel="noreferrer">
              termini d&apos;uso
            </a>{' '}
            e l&apos;
            <a href="/privacy" target="_blank" rel="noreferrer">
              informativa privacy
            </a>
          </label>
        </div>
        {erroreDi('accettoTermini') && (
          <p role="alert" className={styles.erroreGenerale}>
            {erroreDi('accettoTermini')}
          </p>
        )}
        <Pulsante type="submit" disabled={invioInCorso}>
          {invioInCorso ? 'Registrazione in corso…' : 'Crea account'}
        </Pulsante>
      </form>
      <PulsanteGoogle dopo={aggiungi ? '/' : (ritorno?.da ?? '/')} aggiungi={aggiungi} />
      <p className={styles.link}>
        Hai già un account? <Link to={aggiungi ? '/accedi?aggiungi=1' : '/accedi'} state={ritorno}>Accedi</Link>
      </p>
    </main>
  )
}
