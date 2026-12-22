import { lazy, Suspense, useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { ErroreApi } from '../../api/client.js'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import AzioniEvento from '../../componenti/AzioniEvento/AzioniEvento.jsx'
import EventiSimili from '../../componenti/EventiSimili/EventiSimili.jsx'
import Iscrizione from '../../componenti/Iscrizione/Iscrizione.jsx'
import CiVado from '../../componenti/CiVado/CiVado.jsx'
import Cuore from '../../componenti/Cuore/Cuore.jsx'
import Statistiche from '../../componenti/Cuore/Statistiche.jsx'
import Spunta from '../../componenti/Spunta/Spunta.jsx'
import Segnala from '../../componenti/Segnala/Segnala.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import { formattaDataOra, formattaPrezzo } from '../../utilita/date.js'
import styles from './DettaglioEvento.module.css'

// La mappa (e la libreria Leaflet) si scarica solo quando serve
const Mappa = lazy(() => import('../../componenti/Mappa/Mappa.jsx'))

export default function DettaglioEvento() {
  const { id } = useParams()
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [errore, setErrore] = useState(null)

  const { data: evento, isPending, error } = useQuery({
    queryKey: ['evento', id],
    queryFn: () => api.dettaglioEvento(id),
    retry: (tentativi, e) => !(e instanceof ErroreApi && e.stato < 500) && tentativi < 2,
  })

  // Una visita in più (il backend ne conta al massimo una ogni mezz'ora; se non riesce, pazienza)
  useEffect(() => {
    api.contaVisita(id).catch(() => {})
  }, [id])

  const cancella = useMutation({
    mutationFn: () => api.cancellaEvento(id),
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: ['evento', id] })
      queryClient.invalidateQueries({ queryKey: ['eventi'] })
      queryClient.invalidateQueries({ queryKey: ['mieiEventi'] })
      navigate('/i-miei-eventi', { replace: true })
    },
    onError: (e) => setErrore(e.message),
  })

  if (isPending) return <main className={styles.pagina}>Carico l’evento…</main>
  if (error) {
    const nonEsiste = error instanceof ErroreApi && error.stato === 404
    return (
      <main className={styles.pagina}>
        <h1>{nonEsiste ? 'Evento non trovato' : 'Qualcosa è andato storto'}</h1>
        <p>{nonEsiste ? 'Questo evento non esiste, o è stato cancellato.' : error.message}</p>
        <Link to="/">← Torna agli eventi</Link>
      </main>
    )
  }

  const mio = utente && utente.username === evento.organizzatore.username
  const nomeOrganizzatore = evento.organizzatore.nome || `@${evento.organizzatore.username}`

  function conferma() {
    if (window.confirm('Vuoi cancellare questo evento? Non si può annullare.')) {
      setErrore(null)
      cancella.mutate()
    }
  }

  return (
    <main className={styles.pagina}>
      <p>
        <Link to="/">Tutti gli eventi</Link>
      </p>
      {!evento.visibile && (
        <p role="status" className={styles.nascosto}>
          Questo evento è nascosto: lo vedi solo tu.
        </p>
      )}
      <div className={styles.colonne}>
        <div className={styles.principale}>
          {evento.foto.length > 0 && (
            <ul className={styles.galleria} aria-label="Foto dell'evento">
              {evento.foto.map((f, i) => (
                <li key={f.id}>
                  <a href={f.url} target="_blank" rel="noopener noreferrer">
                    <img src={i === 0 ? f.url : f.miniatura} alt={`Foto ${i + 1} di ${evento.titolo}`} className={styles.foto} />
                  </a>
                </li>
              ))}
            </ul>
          )}
          <h1 className={styles.titolo}>{evento.titolo}</h1>
          <p className={styles.chip}>
            {evento.categorie.map((c) => (
              <span key={c.id} className={styles.categoria}>
                {c.nome}
              </span>
            ))}
          </p>
          {evento.descrizione && <p className={styles.descrizione}>{evento.descrizione}</p>}
          {evento.linkEsterno && (
            <p>
              <a href={evento.linkEsterno} target="_blank" rel="noopener noreferrer nofollow">
                Maggiori informazioni
              </a>
            </p>
          )}
          <Iscrizione evento={evento} />
          <Suspense fallback={<p>Carico la mappa…</p>}>
            <Mappa latitudine={evento.latitudine} longitudine={evento.longitudine} descrizione={`Mappa: ${evento.luogo}`} />
          </Suspense>
        </div>

        {/* Il "biglietto": quando, dove, quanto */}
        <aside className={styles.biglietto} aria-label="Informazioni sull'evento">
          <p className={styles.quando}>
            {formattaDataOra(evento.inizio)}
            {evento.fine && <span>fino a {formattaDataOra(evento.fine)}</span>}
          </p>
          <p className={styles.luogo}>
            <strong>{evento.luogo}</strong>
            <br />
            {evento.indirizzo}
            <br />
            <a
              href={`https://www.openstreetmap.org/?mlat=${evento.latitudine}&mlon=${evento.longitudine}#map=16/${evento.latitudine}/${evento.longitudine}`}
              target="_blank"
              rel="noopener noreferrer"
            >
              Vedi sulla mappa
            </a>
          </p>
          <div className={styles.strappo} />
          <p className={styles.prezzo}>{formattaPrezzo(evento.prezzo)}</p>
          <div className={styles.cuoreRiga}>
            <Cuore evento={evento} />
            <Statistiche evento={evento} />
          </div>
          <CiVado evento={evento} />
          <AzioniEvento evento={evento} />
          <p className={styles.organizzatore}>
            Organizzato da{' '}
            <Link to={`/@${evento.organizzatore.username}`}>
              <strong>{nomeOrganizzatore}</strong>
              <Spunta verificato={evento.organizzatore.verificato} />
            </Link>
          </p>
          {mio && (
            <div className={styles.azioni}>
              <Link to={`/eventi/${evento.id}/modifica`} className={styles.modifica}>
                Modifica
              </Link>
              <Link to={`/eventi/nuovo?copiaDa=${evento.id}`} className={styles.modifica}>
                Duplica
              </Link>
              <Pulsante variante="secondario" onClick={conferma} disabled={cancella.isPending}>
                {cancella.isPending ? 'Cancello…' : 'Cancella'}
              </Pulsante>
            </div>
          )}
          {!mio && <Segnala idEvento={evento.id} />}
        </aside>
      </div>
      <EventiSimili idEvento={evento.id} />
      {errore && (
        <p role="alert" className={styles.errore}>
          {errore}
        </p>
      )}
    </main>
  )
}
