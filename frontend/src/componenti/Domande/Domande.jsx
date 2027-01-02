import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Segnala from '../Segnala/Segnala.jsx'
import { MOTIVI_CONTENUTI } from '../Segnala/motivi.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { tempoFa } from '../../utilita/date.js'
import Avatar from '../Avatar/Avatar.jsx'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import RimandaConferma from '../RimandaConferma/RimandaConferma.jsx'
import styles from './Domande.module.css'
import { chiaveCommenti } from '../Recensioni/chiavi.js'

const MAX_DOMANDA = 300
const MAX_RISPOSTA = 1000

// La scheda «Commenti» sotto l'evento: commenti e domande («C'è parcheggio?»), chi organizza risponde, tutti leggono.
// Sta dentro RecensioniECommenti. Nel codice si chiamano ancora "domande".
export default function Domande({ evento, nomeOrganizzatore }) {
  const { utente } = useAutenticazione()
  const queryClient = useQueryClient()
  const chiave = chiaveCommenti(evento.id, utente)
  const richiesta = useQuery({ queryKey: chiave, queryFn: () => api.domande(evento.id) })
  const { data } = richiesta
  const [testo, setTesto] = useState('')

  const aggiorna = (nuove) => queryClient.setQueryData(chiave, nuove)
  const chiedi = useMutation({
    mutationFn: () => api.chiedi(evento.id, testo.trim()),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      setTesto('')
      mostraMessaggio('Commento pubblicato: se chi organizza risponde, ti avvisiamo')
    },
  })

  if (!data && richiesta.isError) return <ErroreCaricamento query={richiesta} cosa="i commenti" />
  if (!data) return <p className={styles.nota}>Carico i commenti…</p>
  const { elenco, puoiChiedere, puoiRispondere } = data

  return (
    <div>

      {puoiChiedere && !utente?.emailVerificata && (
        <p role="status" className={styles.daConfermare}>
          Per commentare conferma prima la tua email: ti abbiamo scritto un link a <strong>{utente?.email}</strong>.{' '}
          <RimandaConferma />
        </p>
      )}
      {puoiChiedere && utente?.emailVerificata && (
        <form
          className={styles.chiedi}
          onSubmit={(e) => {
            e.preventDefault()
            if (testo.trim().length >= 3) chiedi.mutate()
          }}
        >
          <label htmlFor="nuova-domanda" className={styles.etichetta}>
            Scrivi un commento o fai una domanda a {nomeOrganizzatore}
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
              {chiedi.isPending ? 'Invio…' : 'Pubblica'}
            </button>
          </div>
          {chiedi.isError && (
            <p role="alert" className={styles.errore}>
              {chiedi.error.message}
            </p>
          )}
        </form>
      )}
      {!utente && (
        <p className={styles.nota}>
          <Link to="/accedi" state={{ da: `/eventi/${evento.id}#commenti` }}>
            Accedi
          </Link>{' '}
          per commentare o fare una domanda a chi organizza.
        </p>
      )}

      {elenco.length === 0 ? (
        <p className={styles.nota}>
          {puoiRispondere
            ? 'Ancora nessun commento. Quando qualcuno scrive, ti arriva un avviso nella campanella.'
            : 'Ancora nessun commento.'}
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
    </div>
  )
}

function Domanda({ domanda, evento, nomeOrganizzatore, puoiRispondere, aggiorna }) {
  const { utente } = useAutenticazione()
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
      mostraMessaggio('Commento cancellato')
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
                if (window.confirm('Vuoi cancellare questo commento (e la sua risposta)?')) cancella.mutate()
              }}
            >
              Cancella
            </button>
          )}
        </div>
      )}
      {/* Chi organizza un commento lo può già cancellare; gli altri lo segnalano */}
      {utente && !domanda.mia && !puoiRispondere && (
        <Segnala
          compatto
          etichetta="Segnala"
          indirizzo={`/api/eventi/${evento.id}/domande/${domanda.id}/segnalazioni`}
          motivi={MOTIVI_CONTENUTI}
        />
      )}
    </li>
  )
}
