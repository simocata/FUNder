import { lazy, Suspense, useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { ErroreApi } from '../../api/client.js'
import * as api from '../../api/eventi.js'
import * as apiProfili from '../../api/profili.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import AzioniEvento from '../../componenti/AzioniEvento/AzioniEvento.jsx'
import EventiSimili from '../../componenti/EventiSimili/EventiSimili.jsx'
import Iscrizione from '../../componenti/Iscrizione/Iscrizione.jsx'
import CiVado from '../../componenti/CiVado/CiVado.jsx'
import CampanellaEvento from '../../componenti/PulsanteCampanella/CampanellaEvento.jsx'
import ChiCiVa from '../../componenti/ChiCiVa/ChiCiVa.jsx'
import CodiceQr from '../../componenti/CodiceQr/CodiceQr.jsx'
import RecensioniECommenti from '../../componenti/RecensioniECommenti/RecensioniECommenti.jsx'
import Galleria from '../../componenti/Galleria/Galleria.jsx'
import MessaggioIscritti from '../../componenti/MessaggioIscritti/MessaggioIscritti.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import Cuore from '../../componenti/Cuore/Cuore.jsx'
import Statistiche from '../../componenti/Cuore/Statistiche.jsx'
import Spunta from '../../componenti/Spunta/Spunta.jsx'
import Segnala from '../../componenti/Segnala/Segnala.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import { eventoFinito, formattaDataOra, formattaPrezzo } from '../../utilita/date.js'
import { useTitolo } from '../../utilita/useTitolo.js'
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

  useTitolo(evento?.titolo ?? (error ? 'Evento non trovato' : null))

  // "Altri eventi di chi organizza": i suoi prossimi, tolto questo
  const { data: altri } = useQuery({
    queryKey: ['eventi', 'profilo', evento?.organizzatore.username, 0],
    queryFn: () => apiProfili.eventiDelProfilo(evento.organizzatore.username, 0),
    enabled: Boolean(evento),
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

  if (isPending)
    return (
      <main className={styles.pagina} aria-busy="true">
        <p className={styles.nascostoAgliOcchi} role="status">
          Carico l’evento…
        </p>
        <div className={styles.colonne} aria-hidden="true">
          <div>
            <div className={`${styles.scheletro} ${styles.scheletroFoto}`} />
            <div className={`${styles.scheletro} ${styles.scheletroTitolo}`} />
            <div className={`${styles.scheletro} ${styles.scheletroRiga}`} />
            <div className={`${styles.scheletro} ${styles.scheletroRiga}`} />
          </div>
          <div className={`${styles.scheletro} ${styles.scheletroBiglietto}`} />
        </div>
      </main>
    )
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
  const finito = eventoFinito(evento)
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
          <div className={styles.galleria}>
            <Galleria foto={evento.foto} titolo={evento.titolo} />
          </div>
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
          <div id="partecipa" className={styles.partecipa}>
            <Iscrizione evento={evento} />
          </div>
          <Suspense fallback={<p>Carico la mappa…</p>}>
            <Mappa latitudine={evento.latitudine} longitudine={evento.longitudine} descrizione={`Mappa: ${evento.luogo}`} />
          </Suspense>
          <RecensioniECommenti evento={evento} mio={mio} nomeOrganizzatore={nomeOrganizzatore} />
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
          </p>
          {/* Le indicazioni stradali si aprono nell'app di mappe del telefono */}
          <p className={styles.indicazioni}>
            <a
              href={`https://www.google.com/maps/dir/?api=1&destination=${evento.latitudine},${evento.longitudine}`}
              target="_blank"
              rel="noopener noreferrer"
            >
              Indicazioni con Google Maps
            </a>
            <a href={`https://maps.apple.com/?daddr=${evento.latitudine},${evento.longitudine}`} target="_blank" rel="noopener noreferrer">
              Con Apple Mappe
            </a>
          </p>
          <div className={styles.strappo} />
          <p className={styles.prezzo}>{formattaPrezzo(evento.prezzo)}</p>
          <div className={styles.cuoreRiga}>
            <Cuore evento={evento} />
            {/* A evento finito non cambierà più niente: la campanella non serve */}
            {utente && !mio && !finito && <CampanellaEvento idEvento={evento.id} />}
            <Statistiche evento={evento} finito={finito} />
          </div>
          <ChiCiVa idEvento={evento.id} finito={finito} />
          <div id="chi-viene" className={styles.partecipa}>
            <CiVado evento={evento} />
          </div>
          <AzioniEvento evento={evento} finito={finito} />
          <CodiceQr link={`${window.location.origin}/eventi/${evento.id}`} nomeFile={`funder-evento-${evento.id}`} etichetta="Codice QR dell’evento" classe={styles.qr} />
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
          {mio && <MessaggioIscritti evento={evento} />}
          {!mio && <Segnala idEvento={evento.id} />}
        </aside>
      </div>
      {altri && altri.contenuto.filter((e) => e.id !== evento.id).length > 0 && (
        <section className={styles.altri} aria-labelledby="titolo-altri">
          <h2 id="titolo-altri">Altri eventi di {nomeOrganizzatore}</h2>
          <ul className={styles.elencoAltri}>
            {altri.contenuto
              .filter((e) => e.id !== evento.id)
              .slice(0, 3)
              .map((e) => (
                <SchedaEvento key={e.id} evento={e} />
              ))}
          </ul>
        </section>
      )}
      <EventiSimili idEvento={evento.id} />
      {/* Sul telefono: prezzo e pulsante sempre in basso, così si partecipa senza cercare */}
      {!mio && (evento.iscrizioniAperte || evento.chiediPartecipazione) && (
        <div className={styles.barraFissa}>
          <div>
            <strong>{formattaPrezzo(evento.prezzo)}</strong>
            <span>{formattaDataOra(evento.inizio)}</span>
          </div>
          <a href={evento.iscrizioniAperte ? '#partecipa' : '#chi-viene'} className={styles.partecipaOra}>
            {evento.iscrizioniAperte ? 'Iscriviti' : 'Ci vado'}
          </a>
        </div>
      )}
      {errore && (
        <p role="alert" className={styles.errore}>
          {errore}
        </p>
      )}
    </main>
  )
}
