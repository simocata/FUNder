import Spunta from '../../componenti/Spunta/Spunta.jsx'
import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import * as api from '../../api/profili.js'
import { ErroreApi } from '../../api/client.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Avatar from '../../componenti/Avatar/Avatar.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import NonTrovata from '../NonTrovata/NonTrovata.jsx'
import home from '../Home/Home.module.css'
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

  const cambiaSegui = useMutation({
    mutationFn: (loSeguo) => (loSeguo ? api.nonSeguire(username) : api.segui(username)),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['profilo', username] })
      queryClient.invalidateQueries({ queryKey: ['eventi', 'seguiti'] })
    },
    onError: (e) => setErrore(e.message),
  })

  if (isPending) return <main className={styles.pagina}>Carico il profilo…</main>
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

  return (
    <main className={styles.pagina}>
      <header className={styles.intestazione}>
        <Avatar foto={profilo.foto} nome={profilo.nome || profilo.username} dimensione={96} />
        <div className={styles.dati}>
          <h1 className={styles.nome}>{profilo.nome || `@${profilo.username}`}<Spunta verificato={profilo.verificato} /></h1>
          {profilo.nome && <p className={styles.username}>@{profilo.username}</p>}
          <p className={styles.conteggi}>
            <strong>{profilo.seguaci}</strong> {profilo.seguaci === 1 ? 'seguace' : 'seguaci'} ·{' '}
            <strong>{profilo.seguiti}</strong> {profilo.seguiti === 1 ? 'seguito' : 'seguiti'}
          </p>
        </div>
      </header>
      {profilo.bio && <p className={styles.bio}>{profilo.bio}</p>}
      {profilo.link && (
        <p>
          <a href={profilo.link} target="_blank" rel="noopener noreferrer nofollow">
            {profilo.link.replace(/^https?:\/\//, '')} ↗
          </a>
        </p>
      )}
      <div className={styles.azioni}>
        {profilo.sonoIo ? (
          <Link to="/impostazioni">Modifica profilo</Link>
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
      </div>
      {errore && (
        <p role="alert" className={home.errore}>
          {errore}
        </p>
      )}

      <h2>Prossimi eventi</h2>
      {eventi && eventi.contenuto.length === 0 && <p className={home.vuoto}>Nessun evento in programma.</p>}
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
    </main>
  )
}
