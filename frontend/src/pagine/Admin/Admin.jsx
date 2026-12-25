import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/admin.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import NonTrovata from '../NonTrovata/NonTrovata.jsx'
import { eventoFinito, formattaDataOra } from '../../utilita/date.js'
import Messaggi from './Messaggi.jsx'
import Panoramica from './Panoramica.jsx'
import Segnalazioni from './Segnalazioni.jsx'
import styles from './Admin.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// Chiave, nome, disegnino (24×24) e, se serve, il numero da mostrare nel pallino
const SEZIONI = [
  ['panoramica', 'Panoramica', 'M4 20V10M10 20V4M16 20v-7M22 20H2'],
  ['segnalazioni', 'Segnalazioni', 'M5 21V4h11l-2 4 2 4H5', 'segnalazioniAperte'],
  ['messaggi', 'Messaggi', 'M3 6h18v12H3zM3 7l9 6 9-6', 'messaggiDaLeggere'],
  ['eventi', 'Eventi', 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4'],
  ['utenti', 'Utenti', 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c0-4 4-6 8-6s8 2 8 6'],
  ['categorie', 'Categorie', 'M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z'],
]

// Il pannello dell'amministratore. Per gli altri la pagina "non esiste"
// (il vero blocco però è nel backend: qui è solo cortesia).
export default function Admin() {
  useTitolo('Dashboard admin')
  const { utente } = useAutenticazione()
  return utente?.ruolo === 'ADMIN' ? <Dashboard /> : <NonTrovata />
}

function Dashboard() {
  const [sezione, setSezione] = useState('panoramica')
  // I pallini con i numeri accanto a Segnalazioni e Messaggi
  const { data: numeri } = useQuery({ queryKey: ['admin', 'riepilogo'], queryFn: api.riepilogo })
  const titolo = SEZIONI.find(([chiave]) => chiave === sezione)[1]

  return (
    <main className={styles.pagina}>
      <nav className={styles.schede} aria-label="Dashboard">
        <p className={styles.marchio}>Dashboard</p>
        {SEZIONI.map(([chiave, nome, disegno, conto]) => (
          <button key={chiave} type="button" className={styles.voce} aria-current={sezione === chiave} onClick={() => setSezione(chiave)}>
            <span className={styles.nomeVoce}>
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d={disegno} />
              </svg>
              {nome}
            </span>
            {numeri?.[conto] > 0 && <span className={styles.conto}>{numeri[conto]}</span>}
          </button>
        ))}
      </nav>
      <div>
        <h1>{titolo}</h1>
        {sezione === 'panoramica' && <Panoramica vai={setSezione} />}
        {sezione === 'segnalazioni' && <Segnalazioni />}
        {sezione === 'messaggi' && <Messaggi />}
        {sezione === 'eventi' && <Eventi />}
        {sezione === 'utenti' && <Utenti />}
        {sezione === 'categorie' && <Categorie />}
      </div>
    </main>
  )
}

function Errore({ errore }) {
  return errore ? (
    <p role="alert" className={styles.errore}>
      {errore}
    </p>
  ) : null
}

function Pagine({ dati, pagina, setPagina }) {
  if (!dati || dati.totalePagine <= 1) return null
  return (
    <nav className={styles.pagine} aria-label="Pagine">
      <Pulsante variante="secondario" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>
        ← Prima
      </Pulsante>
      <span>
        Pagina {dati.pagina + 1} di {dati.totalePagine}
      </span>
      <Pulsante variante="secondario" disabled={pagina + 1 >= dati.totalePagine} onClick={() => setPagina(pagina + 1)}>
        Dopo →
      </Pulsante>
    </nav>
  )
}

function Eventi() {
  const queryClient = useQueryClient()
  const [pagina, setPagina] = useState(0)
  const [errore, setErrore] = useState(null)
  const richiesta = useQuery({
    queryKey: ['admin', 'eventi', pagina],
    queryFn: () => api.eventi(pagina),
    placeholderData: keepPreviousData,
  })
  const { data, isPending } = richiesta
  const dopo = {
    onSuccess: () => {
      setErrore(null)
      queryClient.invalidateQueries({ queryKey: ['admin', 'eventi'] })
      queryClient.invalidateQueries({ queryKey: ['eventi'] })
    },
    onError: (e) => setErrore(e.message),
  }
  const visibilita = useMutation({ mutationFn: ({ id, visibile }) => api.impostaVisibilita(id, visibile), ...dopo })
  const cancella = useMutation({ mutationFn: api.cancellaEvento, ...dopo })

  return (
    <section aria-label="Eventi">
      <Errore errore={errore} />
      {isPending && <p>Carico…</p>}
      {!data && richiesta.isError && <ErroreCaricamento query={richiesta} cosa="gli eventi" />}
      {data && data.contenuto.length === 0 && <p>Nessun evento.</p>}
      <ul className={styles.righe}>
        {data?.contenuto.map((e) => (
          <li key={e.id} className={styles.riga}>
            <div className={styles.testo}>
              <Link to={`/eventi/${e.id}`}>
                <strong>{e.titolo}</strong>
              </Link>
              {!e.visibile && <span className={styles.etichetta}>Nascosto</span>}
              <div className={styles.dettaglio}>
                {formattaDataOra(e.inizio)} · di <Link to={`/@${e.organizzatore.username}`}>@{e.organizzatore.username}</Link>
              </div>
            </div>
            <Pulsante
              variante="secondario"
              disabled={visibilita.isPending}
              onClick={() => visibilita.mutate({ id: e.id, visibile: !e.visibile })}
            >
              {e.visibile ? 'Nascondi' : 'Mostra'}
            </Pulsante>
            <Pulsante
              variante="secondario"
              disabled={cancella.isPending}
              onClick={() => {
                // Chi organizza le recensioni non le può far sparire, un admin sì: meglio dirlo prima
                const recensioni = eventoFinito(e) ? ' Spariscono anche le sue recensioni.' : ''
                if (window.confirm(`Cancellare per sempre «${e.titolo}»? Non si può annullare.${recensioni}`)) cancella.mutate(e.id)
              }}
            >
              Cancella
            </Pulsante>
          </li>
        ))}
      </ul>
      <Pagine dati={data} pagina={pagina} setPagina={setPagina} />
    </section>
  )
}

function Utenti() {
  const queryClient = useQueryClient()
  const [pagina, setPagina] = useState(0)
  const [testo, setTesto] = useState('')
  const [ricerca, setRicerca] = useState('')
  const [errore, setErrore] = useState(null)
  const richiesta = useQuery({
    queryKey: ['admin', 'utenti', ricerca, pagina],
    queryFn: () => api.utenti(ricerca, pagina),
    placeholderData: keepPreviousData,
  })
  const { data, isPending } = richiesta
  const verifica = useMutation({
    mutationFn: ({ id, verificato }) => api.verifica(id, verificato),
    onSuccess: () => {
      setErrore(null)
      ;['admin', 'profilo', 'eventi', 'eventiProfilo', 'evento'].forEach((k) => queryClient.invalidateQueries({ queryKey: k === 'admin' ? ['admin', 'utenti'] : [k] }))
    },
    onError: (e) => setErrore(e.message),
  })
  const sospendi = useMutation({
    mutationFn: ({ id, sospeso }) => api.sospendi(id, sospeso),
    onSuccess: () => {
      setErrore(null)
      queryClient.invalidateQueries({ queryKey: ['admin', 'utenti'] })
      // Gli eventi di un sospeso spariscono dagli elenchi: si ricaricano
      queryClient.invalidateQueries({ queryKey: ['profilo'] })
      queryClient.invalidateQueries({ queryKey: ['eventi'] })
      queryClient.invalidateQueries({ queryKey: ['eventiProfilo'] })
      queryClient.invalidateQueries({ queryKey: ['evento'] })
    },
    onError: (e) => setErrore(e.message),
  })

  return (
    <section aria-label="Utenti">
      <form
        className={styles.cerca}
        onSubmit={(ev) => {
          ev.preventDefault()
          setPagina(0)
          setRicerca(testo.trim())
        }}
      >
        <input
          type="search"
          value={testo}
          onChange={(ev) => setTesto(ev.target.value)}
          placeholder="Cerca per username, nome o email"
          aria-label="Cerca un utente"
        />
        <Pulsante type="submit">Cerca</Pulsante>
      </form>
      <Errore errore={errore} />
      {isPending && <p>Carico…</p>}
      {!data && richiesta.isError && <ErroreCaricamento query={richiesta} cosa="gli utenti" />}
      {data && data.contenuto.length === 0 && <p>Nessun utente trovato.</p>}
      <ul className={styles.righe}>
        {data?.contenuto.map((u) => (
          <li key={u.id} className={styles.riga}>
            <div className={styles.testo}>
              <strong>{u.username ? `@${u.username}` : '(registrazione incompleta)'}</strong>
              {u.ruolo === 'ADMIN' && <span className={styles.etichetta}>Admin</span>}
              {u.sospeso && <span className={styles.etichetta}>Sospeso</span>}
              {u.verificato && <span className={styles.etichetta}>Verificato</span>}
              <div className={styles.dettaglio}>
                {u.email}
                {!u.emailVerificata && ' (email non confermata)'}
              </div>
            </div>
            {u.ruolo !== 'ADMIN' && u.username && !u.sospeso && (
              <Pulsante variante="secondario" disabled={verifica.isPending} onClick={() => verifica.mutate({ id: u.id, verificato: !u.verificato })}>
                {u.verificato ? 'Togli la spunta' : 'Verifica'}
              </Pulsante>
            )}
            {u.ruolo !== 'ADMIN' && (
              <Pulsante
                variante="secondario"
                disabled={sospendi.isPending}
                onClick={() => {
                  if (u.sospeso || window.confirm(`Sospendere ${u.username ? '@' + u.username : u.email}? Verrà disconnesso e non potrà più accedere.`))
                    sospendi.mutate({ id: u.id, sospeso: !u.sospeso })
                }}
              >
                {u.sospeso ? 'Riattiva' : 'Sospendi'}
              </Pulsante>
            )}
          </li>
        ))}
      </ul>
      <Pagine dati={data} pagina={pagina} setPagina={setPagina} />
    </section>
  )
}

function Categorie() {
  const queryClient = useQueryClient()
  const [nome, setNome] = useState('')
  const [errore, setErrore] = useState(null)
  const richiesta = useQuery({ queryKey: ['admin', 'categorie'], queryFn: api.categorie })
  const { data, isPending } = richiesta
  const dopo = {
    onSuccess: () => {
      setErrore(null)
      queryClient.invalidateQueries({ queryKey: ['admin', 'categorie'] })
      queryClient.invalidateQueries({ queryKey: ['categorie'] })
    },
    onError: (e) => setErrore(e.message),
  }
  const crea = useMutation({
    mutationFn: api.creaCategoria,
    ...dopo,
    onSuccess: (...a) => {
      setNome('')
      dopo.onSuccess(...a)
    },
  })
  const attiva = useMutation({ mutationFn: ({ id, attiva }) => api.attivaCategoria(id, attiva), ...dopo })

  return (
    <section aria-label="Categorie">
      <form
        className={styles.cerca}
        onSubmit={(ev) => {
          ev.preventDefault()
          crea.mutate(nome)
        }}
      >
        <input value={nome} onChange={(ev) => setNome(ev.target.value)} maxLength={40} placeholder="Nuova categoria" aria-label="Nome della nuova categoria" />
        <Pulsante type="submit" disabled={crea.isPending || nome.trim() === ''}>
          Aggiungi
        </Pulsante>
      </form>
      <Errore errore={errore} />
      {isPending && <p>Carico…</p>}
      {!data && richiesta.isError && <ErroreCaricamento query={richiesta} cosa="le categorie" />}
      <ul className={styles.righe}>
        {data?.map((c) => (
          <li key={c.id} className={styles.riga}>
            <div className={styles.testo}>
              <strong>{c.nome}</strong>
              {!c.attiva && <span className={styles.etichetta}>Disattivata</span>}
              <div className={styles.dettaglio}>{c.slug}</div>
            </div>
            <Pulsante variante="secondario" disabled={attiva.isPending} onClick={() => attiva.mutate({ id: c.id, attiva: !c.attiva })}>
              {c.attiva ? 'Disattiva' : 'Attiva'}
            </Pulsante>
          </li>
        ))}
      </ul>
    </section>
  )
}
