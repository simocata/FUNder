import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { tempoFa } from '../../utilita/date.js'
import Avatar from '../Avatar/Avatar.jsx'
import styles from './Domande.module.css'

const MAX_DOMANDA = 300
const MAX_RISPOSTA = 1000

// Le domande sotto un evento («C'è parcheggio?»): chi è interessato chiede, chi organizza risponde, tutti leggono.
export default function Domande({ evento, nomeOrganizzatore }) {
  const { utente } = useAutenticazione()
  const queryClient = useQueryClient()
  const { hash } = useLocation()
  const chiave = ['domande', evento.id, utente?.username ?? null]
  const { data } = useQuery({ queryKey: chiave, queryFn: () => api.domande(evento.id) })
  const [testo, setTesto] = useState('')

  // Dall'avviso nella campanella (/eventi/1#domande) si arriva direttamente qui
  useEffect(() => {
    if (data && hash === '#domande') document.getElementById('domande')?.scrollIntoView({ block: 'start' })
  }, [data, hash])

  const aggiorna = (nuove) => queryClient.setQueryData(chiave, nuove)
  const chiedi = useMutation({
    mutationFn: () => api.chiedi(evento.id, testo.trim()),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      setTesto('')
      mostraMessaggio('Domanda inviata: ti avvisiamo quando arriva la risposta')
    },
  })

  if (!data) return null
  const finito = new Date(evento.fine ?? evento.inizio) < new Date()
  const { elenco, puoiChiedere, puoiRispondere } = data

  return (
    <section id="domande" className={styles.domande} aria-labelledby="titolo-domande">
      <h2 id="titolo-domande">
        Domande{elenco.length > 0 && <span className={styles.conta}>{elenco.length}</span>}
      </h2>

      {puoiChiedere && (
        <form
          className={styles.chiedi}
          onSubmit={(e) => {
            e.preventDefault()
            if (testo.trim().length >= 3) chiedi.mutate()
          }}
        >
          <label htmlFor="nuova-domanda" className={styles.etichetta}>
            Hai un dubbio? Chiedi a {nomeOrganizzatore}
          </label>
          <textarea
            id="nuova-domanda"
            value={testo}
            onChange={(e) => setTesto(e.target.value)}
            maxLength={MAX_DOMANDA}
            rows={2}
            placeholder="Es. C’è parcheggio? Si può portare il cane?"
          />
          <div className={styles.fondo}>
            <small>
              {testo.length}/{MAX_DOMANDA}
            </small>
            <button type="submit" className={styles.invia} disabled={chiedi.isPending || testo.trim().length < 3}>
              {chiedi.isPending ? 'Invio…' : 'Chiedi'}
            </button>
          </div>
          {chiedi.isError && (
            <p role="alert" className={styles.errore}>
              {chiedi.error.message}
            </p>
          )}
        </form>
      )}
      {!utente && !finito && (
        <p className={styles.nota}>
          <Link to="/accedi" state={{ da: `/eventi/${evento.id}#domande` }}>
            Accedi
          </Link>{' '}
          per fare una domanda a chi organizza.
        </p>
      )}

      {elenco.length === 0 ? (
        <p className={styles.nota}>
          {puoiRispondere
            ? 'Ancora nessuna domanda. Quando qualcuno ne fa una, ti arriva un avviso nella campanella.'
            : 'Ancora nessuna domanda.'}
        </p>
      ) : (
        <ul className={styles.elenco}>
          {elenco.map((d) => (
            <Domanda
              key={d.id}
              domanda={d}
              evento={evento}
              nomeOrganizzatore={nomeOrganizzatore}
              puoiRispondere={puoiRispondere}
              aggiorna={aggiorna}
            />
          ))}
        </ul>
      )}
    </section>
  )
}

function Domanda({ domanda, evento, nomeOrganizzatore, puoiRispondere, aggiorna }) {
  const [scrivo, setScrivo] = useState(false)
  const [risposta, setRisposta] = useState(domanda.risposta ?? '')
  const nome = domanda.autore.nome || `@${domanda.autore.username}`

  const rispondi = useMutation({
    mutationFn: () => api.rispondiDomanda(evento.id, domanda.id, risposta.trim()),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      setScrivo(false)
      mostraMessaggio('Risposta pubblicata')
    },
  })
  const cancella = useMutation({
    mutationFn: () => api.cancellaDomanda(evento.id, domanda.id),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      mostraMessaggio('Domanda cancellata')
    },
    onError: (errore) => mostraMessaggio(errore.message),
  })

  return (
    <li className={styles.domanda}>
      <div className={styles.testa}>
        <Link to={`/@${domanda.autore.username}`} className={styles.autore}>
          <Avatar foto={domanda.autore.foto} dimensione={32} />
          <strong>{nome}</strong>
        </Link>
        <span className={styles.quando}>{tempoFa(domanda.creataIl)}</span>
      </div>
      <p className={styles.testo}>{domanda.testo}</p>

      {domanda.risposta && !scrivo && (
        <div className={styles.risposta}>
          <p className={styles.chiRisponde}>
            <strong>{nomeOrganizzatore}</strong> · organizza · {tempoFa(domanda.rispostaIl)}
          </p>
          <p className={styles.testo}>{domanda.risposta}</p>
        </div>
      )}
      {!domanda.risposta && !puoiRispondere && <p className={styles.attesa}>In attesa di risposta</p>}

      {scrivo && (
        <form
          className={styles.rispondi}
          onSubmit={(e) => {
            e.preventDefault()
            if (risposta.trim()) rispondi.mutate()
          }}
        >
          <label htmlFor={`risposta-${domanda.id}`} className={styles.etichetta}>
            La tua risposta (la vedono tutti)
          </label>
          <textarea
            id={`risposta-${domanda.id}`}
            value={risposta}
            onChange={(e) => setRisposta(e.target.value)}
            maxLength={MAX_RISPOSTA}
            rows={3}
            autoFocus
          />
          <div className={styles.fondo}>
            <button type="button" className={styles.piccolo} onClick={() => setScrivo(false)}>
              Annulla
            </button>
            <button type="submit" className={styles.invia} disabled={rispondi.isPending || !risposta.trim()}>
              {rispondi.isPending ? 'Pubblico…' : 'Pubblica la risposta'}
            </button>
          </div>
          {rispondi.isError && (
            <p role="alert" className={styles.errore}>
              {rispondi.error.message}
            </p>
          )}
        </form>
      )}

      {!scrivo && (puoiRispondere || domanda.puoiCancellare) && (
        <div className={styles.azioni}>
          {puoiRispondere && (
            <button
              type="button"
              className={domanda.risposta ? styles.piccolo : styles.rispondiOra}
              onClick={() => {
                setRisposta(domanda.risposta ?? '')
                setScrivo(true)
              }}
            >
              {domanda.risposta ? 'Modifica la risposta' : 'Rispondi'}
            </button>
          )}
          {domanda.puoiCancellare && (
            <button
              type="button"
              className={styles.piccolo}
              disabled={cancella.isPending}
              onClick={() => {
                if (window.confirm('Vuoi cancellare questa domanda (e la sua risposta)?')) cancella.mutate()
              }}
            >
              Cancella
            </button>
          )}
        </div>
      )}
    </li>
  )
}
