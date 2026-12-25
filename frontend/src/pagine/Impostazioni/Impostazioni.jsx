import { useEffect, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/profili.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Avatar from '../../componenti/Avatar/Avatar.jsx'
import SceltaAvatar from '../../componenti/Avatar/SceltaAvatar.jsx'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { cancellaBozza } from '../../utilita/bozze.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { useTitolo } from '../../utilita/useTitolo.js'
import Accesso from './Accesso.jsx'
import stili from './Impostazioni.module.css'

const MAX_BYTE_FOTO = 2 * 1024 * 1024

// Le impostazioni: foto, profilo pubblico, eliminazione dell'account.
export default function Impostazioni() {
  const { utente } = useAutenticazione()
  useTitolo('Impostazioni')
  // Il modulo parte dai dati attuali; "key" lo ricrea se i dati cambiano da fuori
  return <ImpostazioniDi key={utente.id} utente={utente} />
}

function ImpostazioniDi({ utente }) {
  const { impostaUtente } = useAutenticazione()
  const queryClient = useQueryClient()

  const [dati, setDati] = useState({
    username: utente.username ?? '',
    nome: utente.nome ?? '',
    bio: utente.bio ?? '',
    link: utente.link ?? '',
  })
  const [errore, setErrore] = useState(null) // { campo, messaggio }
  const [salvato, setSalvato] = useState(false)
  const [invio, setInvio] = useState(false)
  const [erroreFoto, setErroreFoto] = useState(null)
  const [fotoInCorso, setFotoInCorso] = useState(false)
  const campoFoto = useRef(null)
  const [password, setPassword] = useState('') // chi entra con Google non ha una password: scrive ELIMINA
  const [erroreElimina, setErroreElimina] = useState(null)
  const [eliminando, setEliminando] = useState(false)

  // Arrivando da "Scegli quali email ricevere" (/impostazioni#avvisi) si va dritti a quel punto
  useEffect(() => {
    if (window.location.hash) document.getElementById(window.location.hash.slice(1))?.scrollIntoView()
  }, [])

  const cambia = (campo) => (valore) => {
    setDati((d) => ({ ...d, [campo]: valore }))
    setSalvato(false)
  }
  const erroreDi = (campo) => (errore?.campo === campo ? errore.messaggio : undefined)

  function profiloCambiato() {
    // I profili e gli eventi già in memoria hanno il vecchio nome/foto: si ricaricano
    queryClient.invalidateQueries({ queryKey: ['profilo'] })
    queryClient.invalidateQueries({ queryKey: ['eventi'] })
    queryClient.invalidateQueries({ queryKey: ['eventiProfilo'] })
    queryClient.invalidateQueries({ queryKey: ['evento'] })
    queryClient.invalidateQueries({ queryKey: ['mieiEventi'] })
  }

  async function salva(evento) {
    evento.preventDefault()
    setErrore(null)
    setSalvato(false)
    setInvio(true)
    try {
      impostaUtente(await api.modificaProfilo(dati))
      profiloCambiato()
      setSalvato(true)
    } catch (e) {
      setErrore({ campo: e.campo, messaggio: e.message })
    } finally {
      setInvio(false)
    }
  }

  async function scegliFoto(evento) {
    const file = evento.target.files[0]
    evento.target.value = ''
    if (!file) return
    setErroreFoto(null)
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      setErroreFoto('Puoi usare solo foto JPEG, PNG o WebP.')
      return
    }
    if (file.size > MAX_BYTE_FOTO) {
      setErroreFoto('La foto profilo può pesare al massimo 2 MB.')
      return
    }
    await caricaFoto(file)
  }

  // Vale per una foto scelta dal computer, per un omino e per le iniziali
  async function caricaFoto(file) {
    setErroreFoto(null)
    setFotoInCorso(true)
    try {
      const aggiornato = await api.cambiaFoto(file)
      impostaUtente(aggiornato)
      profiloCambiato()
      return aggiornato.foto
    } catch (e) {
      setErroreFoto(e.message)
    } finally {
      setFotoInCorso(false)
    }
  }

  async function togliFoto() {
    setErroreFoto(null)
    setFotoInCorso(true)
    try {
      impostaUtente(await api.togliFoto())
      profiloCambiato()
    } catch (e) {
      setErroreFoto(e.message)
    } finally {
      setFotoInCorso(false)
    }
  }

  async function elimina(evento) {
    evento.preventDefault()
    if (!window.confirm('Vuoi eliminare il tuo account? Spariscono profilo, eventi e foto. Non si può annullare.')) return
    setErroreElimina(null)
    setEliminando(true)
    try {
      await api.eliminaAccount(utente.haPassword ? { password } : { conferma: password })
      cancellaBozza(utente.id)
      // Si riparte da zero con la home: niente dati rimasti in memoria
      window.location.replace('/')
    } catch (e) {
      setErroreElimina(e.message)
      setEliminando(false)
    }
  }

  return (
    <main className={styles.pagina}>
      <h1>Impostazioni</h1>
      <p>
        <Link to={`/@${utente.username}`}>Vedi il tuo profilo pubblico</Link>
      </p>

      <section aria-labelledby="titolo-foto">
        <h2 id="titolo-foto">Foto profilo</h2>
        <p>
          <Avatar foto={utente.foto} nome={utente.nome || utente.username} dimensione={96} />
        </p>
        <input
          ref={campoFoto}
          type="file"
          accept="image/jpeg,image/png,image/webp"
          onChange={scegliFoto}
          disabled={fotoInCorso}
          aria-label="Scegli una foto profilo"
        />{' '}
        {utente.foto && (
          <Pulsante type="button" variante="secondario" onClick={togliFoto} disabled={fotoInCorso}>
            Togli la foto
          </Pulsante>
        )}
        <p>Massimo 2 MB. JPEG, PNG o WebP.</p>
        <SceltaAvatar nome={utente.nome || utente.username} foto={utente.foto} occupato={fotoInCorso} onScelta={caricaFoto} />
        {fotoInCorso && <p role="status">Carico…</p>}
        {erroreFoto && (
          <p role="alert" className={styles.erroreGenerale}>
            {erroreFoto}
          </p>
        )}
      </section>

      <section aria-labelledby="titolo-profilo">
        <h2 id="titolo-profilo">Profilo pubblico</h2>
        <form onSubmit={salva} className={styles.modulo}>
          {errore && !errore.campo && (
            <p role="alert" className={styles.erroreGenerale}>
              {errore.messaggio}
            </p>
          )}
          <Campo
            etichetta="Username"
            valore={dati.username}
            onChange={cambia('username')}
            errore={erroreDi('username')}
            autoCapitalize="none"
            spellCheck={false}
            aiuto="Cambiandolo, l’indirizzo del tuo profilo cambia."
            required
          />
          <Campo etichetta="Nome (facoltativo)" valore={dati.nome} onChange={cambia('nome')} errore={erroreDi('nome')} maxLength={100} />
          <Campo
            etichetta="Bio (facoltativa)"
            tipo="textarea"
            valore={dati.bio}
            onChange={cambia('bio')}
            errore={erroreDi('bio')}
            maxLength={150}
            aiuto={`${dati.bio.length}/150`}
          />
          <Campo etichetta="Link (facoltativo)" tipo="url" valore={dati.link} onChange={cambia('link')} errore={erroreDi('link')} maxLength={500} aiuto="Il tuo sito o il tuo Instagram: https://…" />
          <Pulsante type="submit" disabled={invio}>
            {invio ? 'Salvo…' : 'Salva'}
          </Pulsante>
          {salvato && (
            <p role="status" className={styles.successo}>
              Salvato.
            </p>
          )}
        </form>
      </section>

      <Copertina utente={utente} onCambiata={profiloCambiato} />
      <Avvisi utente={utente} />
      <Accesso utente={utente} />

      <section aria-labelledby="titolo-elimina">
        <h2 id="titolo-elimina">Elimina l’account</h2>
        <details>
          <summary>Voglio eliminare il mio account</summary>
          <p>
            Spariranno per sempre il tuo profilo, i tuoi eventi, le foto e chi ti segue.{' '}
            {utente.haPassword ? 'Per confermare scrivi la tua password.' : 'Per confermare scrivi ELIMINA.'}
          </p>
          <form onSubmit={elimina} className={styles.modulo}>
            {erroreElimina && (
              <p role="alert" className={styles.erroreGenerale}>
                {erroreElimina}
              </p>
            )}
            <Campo
              etichetta={utente.haPassword ? 'Password' : 'Scrivi ELIMINA'}
              tipo={utente.haPassword ? 'password' : 'text'}
              valore={password}
              onChange={setPassword}
              autoComplete={utente.haPassword ? 'current-password' : 'off'}
              required
            />
            <Pulsante type="submit" variante="secondario" disabled={eliminando || password === ''}>
              {eliminando ? 'Elimino…' : 'Elimina il mio account'}
            </Pulsante>
          </form>
        </details>
      </section>
    </main>
  )
}

const MAX_BYTE_COPERTINA = 5 * 1024 * 1024

// La foto larga in cima al profilo pubblico
function Copertina({ utente, onCambiata }) {
  const { impostaUtente } = useAutenticazione()
  const [occupato, setOccupato] = useState(false)
  const [errore, setErrore] = useState(null)

  async function esegui(azione) {
    setErrore(null)
    setOccupato(true)
    try {
      impostaUtente(await azione())
      onCambiata()
    } catch (e) {
      setErrore(e.message)
    } finally {
      setOccupato(false)
    }
  }

  function scegli(evento) {
    const file = evento.target.files[0]
    evento.target.value = ''
    if (!file) return
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) return setErrore('Puoi usare solo foto JPEG, PNG o WebP.')
    if (file.size > MAX_BYTE_COPERTINA) return setErrore('La copertina può pesare al massimo 5 MB.')
    esegui(() => api.cambiaCopertina(file))
  }

  return (
    <section aria-labelledby="titolo-copertina">
      <h2 id="titolo-copertina">Copertina del profilo</h2>
      {utente.copertina ? (
        <img src={utente.copertina} alt="La tua copertina" className={stili.copertina} />
      ) : (
        <p>Una foto larga (meglio orizzontale) in cima al tuo profilo: il tuo locale, il tuo gruppo, il tuo quartiere.</p>
      )}
      <input type="file" accept="image/jpeg,image/png,image/webp" onChange={scegli} disabled={occupato} aria-label="Scegli una copertina" />{' '}
      {utente.copertina && (
        <Pulsante type="button" variante="secondario" onClick={() => esegui(api.togliCopertina)} disabled={occupato}>
          Togli la copertina
        </Pulsante>
      )}
      {occupato && <p role="status">Carico…</p>}
      {errore && (
        <p role="alert" className={styles.erroreGenerale}>
          {errore}
        </p>
      )}
    </section>
  )
}

const SCELTE = [
  ['nuoviEventi', 'avvisiNuoviEventi', 'Nuovi eventi dei profili con la campanella', 'Un’email quando pubblica un evento un profilo di cui hai attivato gli avvisi (🔔 sul suo profilo).'],
  ['promemoria', 'avvisiPromemoria', 'Promemoria il giorno prima', 'Per gli eventi a cui hai messo il cuore o detto «Ci vado».'],
  ['riepilogo', 'avvisiRiepilogo', 'Il weekend in arrivo', 'Ogni giovedì, i 5 eventi più amati del fine settimana.'],
]

// Quali email ricevere (nella campanella gli avvisi arrivano comunque) e chi vede che partecipi
function Avvisi({ utente }) {
  const { impostaUtente } = useAutenticazione()
  const [occupato, setOccupato] = useState(false)

  async function cambia(campo, valore) {
    setOccupato(true)
    try {
      impostaUtente(await api.cambiaAvvisi({ [campo]: valore }))
      mostraMessaggio('Salvato')
    } catch (e) {
      mostraMessaggio(e.message)
    } finally {
      setOccupato(false)
    }
  }

  return (
    <>
      <section aria-labelledby="titolo-avvisi" id="avvisi">
        <h2 id="titolo-avvisi">Email che vuoi ricevere</h2>
        <p className={stili.tenue}>Gli avvisi nella campanella arrivano sempre; qui scegli quali ricevere anche per email.</p>
        {!utente.emailVerificata && (
          <p className={stili.tenue}>Le email partono solo dopo che hai confermato il tuo indirizzo.</p>
        )}
        {SCELTE.map(([campo, chiave, titolo, spiega]) => (
          <label key={campo} className={stili.scelta}>
            <span>
              <strong>{titolo}</strong>
              <small>{spiega}</small>
            </span>
            <input type="checkbox" role="switch" checked={utente[chiave]} disabled={occupato} onChange={(e) => cambia(campo, e.target.checked)} />
          </label>
        ))}
      </section>
      <section aria-labelledby="titolo-privacy">
        <h2 id="titolo-privacy">Privacy</h2>
        <label className={stili.scelta}>
          <span>
            <strong>Mostra la mia foto tra chi partecipa</strong>
            <small>Sugli eventi a cui ti iscrivi o dici «Ci vado», gli altri vedono la tua foto e il tuo nome tra «chi ci va». Se è spento, conti solo nel numero.</small>
          </span>
          <input
            type="checkbox"
            role="switch"
            checked={utente.mostraPartecipazioni}
            disabled={occupato}
            onChange={(e) => cambia('mostraPartecipazioni', e.target.checked)}
          />
        </label>
      </section>
    </>
  )
}
