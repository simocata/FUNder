import Spunta from '../../componenti/Spunta/Spunta.jsx'
import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, Navigate, useParams } from 'react-router'
import * as api from '../../api/profili.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import { ErroreApi } from '../../api/client.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Avatar from '../../componenti/Avatar/Avatar.jsx'
import CodiceQr from '../../componenti/CodiceQr/CodiceQr.jsx'
import Finestra from '../../componenti/Finestra/Finestra.jsx'
import { useTitolo } from '../../utilita/useTitolo.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import PulsanteCampanella from '../../componenti/PulsanteCampanella/PulsanteCampanella.jsx'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import NonTrovata from '../NonTrovata/NonTrovata.jsx'
import home from '../Home/Home.module.css'
import VotiProfilo, { MediaProfilo } from '../../componenti/Recensioni/VotiProfilo.jsx'
import styles from './Profilo.module.css'

// L'indirizzo /@username: React Router non sa leggere un "@" davanti a un parametro,
// quindi la rotta è /:handle e qui controlliamo che cominci con "@".
export default function Profilo() {
  const { handle } = useParams()
  if (!handle.startsWith('@') || handle.length < 2) return <NonTrovata />
  // key: passando a un altro profilo si riparte dalla prima pagina e senza vecchi errori
  return <ProfiloDi key={handle} username={handle.slice(1)} />
}

function ProfiloDi({ username }) {
  const { utente } = useAutenticazione()
  const queryClient = useQueryClient()
  const [pagina, setPagina] = useState(0)
  const [errore, setErrore] = useState(null)
  const [elenco, setElenco] = useState(null) // 'seguaci' | 'seguiti' | null
  const [vediPassati, setVediPassati] = useState(false)

  // Il profilo cambia se si è loggati o no (loSeguo): la chiave include l'utente
  const chiave = ['profilo', username, utente?.id ?? null]
  const { data: profilo, isPending, error } = useQuery({
    queryKey: chiave,
    queryFn: () => api.profilo(username),
    retry: (tentativi, e) => !(e instanceof ErroreApi && e.stato < 500) && tentativi < 2,
  })
  const { data: eventi } = useQuery({
    queryKey: ['eventiProfilo', username, pagina],
    queryFn: () => api.eventiDelProfilo(username, pagina),
    placeholderData: keepPreviousData,
    enabled: Boolean(profilo),
  })

  const { data: passati } = useQuery({
    queryKey: ['eventiProfilo', username, 'passati'],
    queryFn: () => api.eventiPassati(username, 0),
    enabled: Boolean(profilo) && vediPassati,
  })

  useTitolo(profilo ? profilo.nome || `@${profilo.username}` : error ? 'Profilo non trovato' : null)

  const cambiaSegui = useMutation({
    mutationFn: (loSeguo) => (loSeguo ? api.nonSeguire(username) : api.segui(username)),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['profilo', username] })
      queryClient.invalidateQueries({ queryKey: ['eventi', 'seguiti'] })
    },
    onError: (e) => setErrore(e.message),
  })

  const cambiaCampanella = useMutation({
    mutationFn: (accesa) => (accesa ? api.accendiCampanella(username) : api.spegniCampanella(username)),
    onSuccess: (_, accesa) => {
      queryClient.invalidateQueries({ queryKey: ['profilo', username] })
      mostraMessaggio(accesa ? 'Ti avviseremo a ogni suo nuovo evento' : 'Niente più avvisi dai suoi eventi')
    },
    onError: (e) => setErrore(e.message),
  })

  if (isPending)
    return (
      <main className={styles.pagina} aria-busy="true">
        <p className={home.nascostoAgliOcchi} role="status">
          Carico il profilo…
        </p>
        <div className={styles.copertinaVuota} aria-hidden="true" />
      </main>
    )
  if (error) {
    const nonEsiste = error instanceof ErroreApi && error.stato === 404
    return (
      <main className={styles.pagina}>
        <h1>{nonEsiste ? 'Profilo non trovato' : 'Qualcosa è andato storto'}</h1>
        <p>{nonEsiste ? `Non c’è nessun profilo @${username}.` : error.message}</p>
        <Link to="/">← Torna agli eventi</Link>
      </main>
    )
  }

  // Ha cambiato username: il vecchio link (anche quello di un QR già stampato) porta qui, e l'indirizzo diventa quello nuovo
  if (profilo.username !== username.toLowerCase()) return <Navigate to={`/@${profilo.username}`} replace />

  return (
    <main className={styles.pagina}>
      {profilo.copertina ? (
        <img src={profilo.copertina} alt="" className={styles.copertina} />
      ) : (
        <div className={styles.copertinaVuota} aria-hidden="true" />
      )}
      <header className={styles.intestazione}>
        <span className={styles.fotoProfilo}>
          <Avatar foto={profilo.foto} nome={profilo.nome || profilo.username} dimensione={112} />
        </span>
        <div className={styles.dati}>
          <h1 className={styles.nome}>{profilo.nome || `@${profilo.username}`}<Spunta verificato={profilo.verificato} /></h1>
          {profilo.nome && <p className={styles.username}>@{profilo.username}</p>}
          <p className={styles.conteggi}>
            <button type="button" className={styles.conteggio} onClick={() => setElenco('seguaci')}>
              <strong>{profilo.seguaci}</strong> {profilo.seguaci === 1 ? 'seguace' : 'seguaci'}
            </button>
            <button type="button" className={styles.conteggio} onClick={() => setElenco('seguiti')}>
              <strong>{profilo.seguiti}</strong> {profilo.seguiti === 1 ? 'seguito' : 'seguiti'}
            </button>
            {profilo.eventiPubblicati > 0 && (
              <span className={styles.conteggio}>
                <strong>{profilo.eventiPubblicati}</strong> {profilo.eventiPubblicati === 1 ? 'evento pubblicato' : 'eventi pubblicati'}
              </span>
            )}
            <MediaProfilo username={profilo.username} classe={styles.conteggio} />
          </p>
          {profilo.categorie.length > 0 && (
            <p className={styles.categorie}>
              Organizza soprattutto:{' '}
              {profilo.categorie.map((c) => (
                <span key={c}>{c}</span>
              ))}
            </p>
          )}
        </div>
      </header>
      {profilo.bio && <p className={styles.bio}>{profilo.bio}</p>}
      {profilo.link && (
        <p>
          <a href={profilo.link} target="_blank" rel="noopener noreferrer nofollow" className={styles.social}>
            <IconaSito link={profilo.link} />
            {nomeSito(profilo.link)}
          </a>
        </p>
      )}
      <div className={styles.azioni}>
        {profilo.sonoIo ? (
          <Link to="/impostazioni" className={styles.modifica}>
            Modifica profilo
          </Link>
        ) : utente ? (
          <Pulsante
            variante={profilo.loSeguo ? 'secondario' : 'primario'}
            disabled={cambiaSegui.isPending}
            onClick={() => {
              setErrore(null)
              cambiaSegui.mutate(profilo.loSeguo)
            }}
          >
            {profilo.loSeguo ? 'Non seguire più' : 'Segui'}
          </Pulsante>
        ) : (
          <Link to="/accedi" state={{ da: `/@${profilo.username}` }}>
            Accedi per seguire
          </Link>
        )}
        {utente && !profilo.sonoIo && profilo.loSeguo && (
          <PulsanteCampanella
            accesa={Boolean(profilo.campanella)}
            onCambia={(accesa) => {
              setErrore(null)
              cambiaCampanella.mutate(accesa)
            }}
            occupato={cambiaCampanella.isPending}
            etichetta="Avvisi sui suoi nuovi eventi"
          />
        )}
        <CodiceQr link={`${window.location.origin}/@${profilo.username}`} nomeFile={`funder-${profilo.username}`} etichetta="Codice QR del profilo" />
      </div>
      {errore && (
        <p role="alert" className={home.errore}>
          {errore}
        </p>
      )}

      <h2>Prossimi eventi</h2>
      {eventi && eventi.contenuto.length === 0 && (
        <div className={home.vuoto}>
          <p className={home.vuotoTitolo}>Nessun evento in programma</p>
          {profilo.sonoIo ? (
            <p>
              <Link to="/eventi/nuovo">Pubblica il tuo primo evento</Link>: chi ti segue con gli avvisi attivi riceverà un avviso.
            </p>
          ) : (
            <p>
              {profilo.campanella
                ? 'Ti avviseremo quando ne pubblica uno.'
                : profilo.loSeguo
                  ? 'Attiva gli avvisi con la campanella: ti diremo quando ne pubblica uno.'
                  : 'Seguilo e attiva gli avvisi: ti diremo quando ne pubblica uno.'}
            </p>
          )}
        </div>
      )}
      {eventi && eventi.contenuto.length > 0 && (
        <ul className={home.elenco}>
          {eventi.contenuto.map((evento) => (
            <SchedaEvento key={evento.id} evento={evento} />
          ))}
        </ul>
      )}
      {eventi && eventi.totalePagine > 1 && (
        <nav className={home.pagine} aria-label="Pagine">
          <Pulsante variante="secondario" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>
            ← Prima
          </Pulsante>
          <span>
            Pagina {eventi.pagina + 1} di {eventi.totalePagine}
          </span>
          <Pulsante variante="secondario" disabled={pagina + 1 >= eventi.totalePagine} onClick={() => setPagina(pagina + 1)}>
            Dopo →
          </Pulsante>
        </nav>
      )}

      {profilo.eventiPubblicati > 0 && (
        <section className={styles.passati} aria-labelledby="titolo-passati">
          <h2 id="titolo-passati">Eventi passati</h2>
          {!vediPassati ? (
            <Pulsante variante="secondario" onClick={() => setVediPassati(true)}>
              Mostra gli eventi passati
            </Pulsante>
          ) : passati && passati.contenuto.length === 0 ? (
            <p className={styles.tenue}>Ancora nessun evento passato.</p>
          ) : (
            passati && (
              <ul className={home.elenco}>
                {passati.contenuto.map((evento) => (
                  <SchedaEvento key={evento.id} evento={evento} />
                ))}
              </ul>
            )
          )}
        </section>
      )}

      <VotiProfilo username={profilo.username} />

      <Finestra aperta={elenco !== null} onChiudi={() => setElenco(null)} titolo={elenco === 'seguiti' ? 'Segue' : 'Seguaci'}>
        <ElencoProfili username={profilo.username} tipo={elenco} onScelto={() => setElenco(null)} />
      </Finestra>
    </main>
  )
}

// Chi segue questo profilo, o chi segue lui
function ElencoProfili({ username, tipo, onScelto }) {
  const richiesta = useQuery({
    queryKey: ['profilo', username, tipo],
    queryFn: () => (tipo === 'seguiti' ? api.seguiti(username) : api.seguaci(username)),
  })
  const { data, isPending } = richiesta
  if (isPending) return <p role="status">Carico…</p>
  if (!data) return <ErroreCaricamento query={richiesta} cosa="l’elenco" />
  if (data.length === 0) return <p className={styles.tenue}>{tipo === 'seguiti' ? 'Non segue ancora nessuno.' : 'Ancora nessun seguace.'}</p>
  return (
    <ul className={styles.elencoProfili}>
      {data.map((p) => (
        <li key={p.username}>
          <Link to={`/@${p.username}`} onClick={onScelto}>
            <Avatar foto={p.foto} dimensione={40} />
            <span>
              <strong>
                {p.nome || `@${p.username}`}
                <Spunta verificato={p.verificato} />
              </strong>
              {p.nome && <small>@{p.username}</small>}
            </span>
          </Link>
        </li>
      ))}
    </ul>
  )
}

// Il nome del sito del link, senza "https://www." (Instagram, Facebook... con il loro nome)
const SITI = [
  [/(^|\.)instagram\.com$/, 'Instagram'],
  [/(^|\.)facebook\.com$/, 'Facebook'],
  [/(^|\.)tiktok\.com$/, 'TikTok'],
  [/(^|\.)(youtube\.com|youtu\.be)$/, 'YouTube'],
  [/(^|\.)(x\.com|twitter\.com)$/, 'X'],
  [/(^|\.)linkedin\.com$/, 'LinkedIn'],
]

function sitoDi(link) {
  try {
    const host = new URL(link).hostname.replace(/^www\./, '')
    return { host, nome: SITI.find(([re]) => re.test(host))?.[1] ?? null }
  } catch {
    return { host: link, nome: null }
  }
}

function nomeSito(link) {
  const { host, nome } = sitoDi(link)
  return nome ?? host
}

function IconaSito({ link }) {
  const { nome } = sitoDi(link)
  const props = { viewBox: '0 0 24 24', width: 18, height: 18, fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true }
  if (nome === 'Instagram')
    return (
      <svg {...props}>
        <rect x="3" y="3" width="18" height="18" rx="5" />
        <circle cx="12" cy="12" r="4" />
        <circle cx="17.5" cy="6.5" r="0.6" fill="currentColor" />
      </svg>
    )
  if (nome === 'Facebook')
    return (
      <svg {...props}>
        <path d="M15 3h-2.5A3.500 3.500 0 0 0 9 6.500V10H6.500v3.500H9V21h3.500v-7.500H15l.5-3.500h-3V7a1 1 0 0 1 1-1H15Z" />
      </svg>
    )
  if (nome === 'YouTube')
    return (
      <svg {...props}>
        <rect x="2.500" y="5" width="19" height="14" rx="4" />
        <path d="m10 9 5 3-5 3Z" fill="currentColor" />
      </svg>
    )
  // Un mappamondo per tutti gli altri siti
  return (
    <svg {...props}>
      <circle cx="12" cy="12" r="9" />
      <path d="M3 12h18M12 3c2.500 3 2.500 15 0 18M12 3c-2.500 3-2.500 15 0 18" />
    </svg>
  )
}
