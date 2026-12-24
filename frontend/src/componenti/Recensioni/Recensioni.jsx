import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { tempoFa } from '../../utilita/date.js'
import Avatar from '../Avatar/Avatar.jsx'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import RimandaConferma from '../RimandaConferma/RimandaConferma.jsx'
import Segnala from '../Segnala/Segnala.jsx'
import { MOTIVI_CONTENUTI } from '../Segnala/motivi.js'
import Stelle, { Stella } from '../Stelle/Stelle.jsx'
import Riepilogo from './Riepilogo.jsx'
import styles from './Recensioni.module.css'
import { chiaveRecensioni } from './chiavi.js'

const MAX_TESTO = 500
const SIGNIFICATO = ['', 'Male', 'Così così', 'Bene', 'Molto bene', 'Benissimo']

// La scheda «Recensioni» sotto l'evento: dopo l'evento chi c'era lascia da 1 a 5 stelle e due righe,
// tutti vedono media e recensioni. Sta dentro RecensioniECommenti.
export default function Recensioni({ evento, mio }) {
  const { utente } = useAutenticazione()
  const queryClient = useQueryClient()
  const chiave = chiaveRecensioni(evento.id, utente)
  const richiesta = useQuery({ queryKey: chiave, queryFn: () => api.recensioni(evento.id) })
  const { data } = richiesta
  const [modifico, setModifico] = useState(false)

  const aggiorna = (nuove) => {
    queryClient.setQueryData(chiave, nuove)
    queryClient.invalidateQueries({ queryKey: ['recensioni-profilo', evento.organizzatore.username] })
  }
  const togli = useMutation({
    mutationFn: () => api.togliVoto(evento.id),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      mostraMessaggio('Recensione cancellata')
    },
    onError: (errore) => mostraMessaggio(errore.message),
  })

  if (!data && richiesta.isError) return <ErroreCaricamento query={richiesta} cosa="le recensioni" />
  if (!data) return <p className={styles.nota}>Carico le recensioni…</p>
  const { riepilogo, elenco, mia, possoVotare, finito } = data
  const altri = elenco.filter((r) => !r.mia)

  return (
    <div>
      {riepilogo.totale > 0 && <Riepilogo riepilogo={riepilogo} />}
      {riepilogo.totale === 0 && (
        <p className={styles.nota}>
          {!finito
            ? 'Le recensioni arrivano dopo l’evento, da chi si era iscritto o aveva risposto «Ci vado».'
            : mio
              ? 'Ancora nessuna recensione: arriveranno da chi c’era.'
              : 'Ancora nessuna recensione.'}
        </p>
      )}

      {possoVotare && (!mia || modifico) && (
        <ModuloVoto
          evento={evento}
          mia={mia}
          onFatto={(nuove) => {
            aggiorna(nuove)
            setModifico(false)
          }}
          onAnnulla={mia ? () => setModifico(false) : null}
        />
      )}
      {mia && !modifico && (
        <div className={styles.mio}>
          <p className={styles.etichetta}>La tua recensione</p>
          <Stelle valore={mia.voto} dimensione={18} />
          {mia.testo && <p className={styles.testo}>{mia.testo}</p>}
          <div className={styles.azioni}>
            {possoVotare && (
              <button type="button" className={styles.piccolo} onClick={() => setModifico(true)}>
                Modifica
              </button>
            )}
            <button
              type="button"
              className={styles.piccolo}
              disabled={togli.isPending}
              onClick={() => {
                if (window.confirm('Vuoi cancellare la tua recensione?')) togli.mutate()
              }}
            >
              Cancella
            </button>
          </div>
        </div>
      )}
      {!utente && finito && (
        <p className={styles.nota}>
          Ci sei stato?{' '}
          <Link to="/accedi" state={{ da: `/eventi/${evento.id}#recensioni` }}>
            Accedi
          </Link>{' '}
          per lasciare una recensione.
        </p>
      )}
      {utente && !mio && !possoVotare && !mia && finito && (
        <p className={styles.nota}>
          Le recensioni le lascia chi si era iscritto o aveva risposto «Ci vado», fino a 30 giorni dopo.
          {!utente.emailVerificata && (
            <>
              {' '}
              Prima però va confermata la tua email. <RimandaConferma />
            </>
          )}
        </p>
      )}

      {altri.length > 0 && (
        <ul className={styles.elenco}>
          {altri.map((r) => (
            <li key={r.autore.username} className={styles.recensione}>
              <div className={styles.testa}>
                <Link to={`/@${r.autore.username}`} className={styles.autore}>
                  <Avatar foto={r.autore.foto} dimensione={32} />
                  <strong>{r.autore.nome || `@${r.autore.username}`}</strong>
                </Link>
                <span className={styles.quando}>{tempoFa(r.quando)}</span>
              </div>
              <Stelle valore={r.voto} dimensione={15} />
              {r.testo && <p className={styles.testo}>{r.testo}</p>}
              {/* Una recensione non la cancella nessuno tranne chi l'ha scritta: anche chi organizza la può solo segnalare */}
              {utente && (
                <Segnala
                  compatto
                  etichetta="Segnala"
                  indirizzo={`/api/eventi/${evento.id}/recensioni/${encodeURIComponent(r.autore.username)}/segnalazioni`}
                  motivi={MOTIVI_CONTENUTI}
                />
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

function ModuloVoto({ evento, mia, onFatto, onAnnulla }) {
  const [voto, setVoto] = useState(mia?.voto ?? 0)
  const [sopra, setSopra] = useState(0)
  const [testo, setTesto] = useState(mia?.testo ?? '')
  const invia = useMutation({
    mutationFn: () => api.vota(evento.id, voto, testo.trim() || null),
    onSuccess: (nuove) => {
      onFatto(nuove)
      mostraMessaggio(mia ? 'Recensione aggiornata' : 'Grazie! La tua recensione è pubblicata')
    },
  })
  const mostrato = sopra || voto

  return (
    <form
      className={styles.modulo}
      onSubmit={(e) => {
        e.preventDefault()
        if (voto) invia.mutate()
      }}
    >
      <fieldset className={styles.scelta}>
        <legend className={styles.etichetta}>{mia ? 'Cambia le stelle' : 'Ci sei stato: quante stelle gli dai?'}</legend>
        <div className={styles.stelleScelta} onMouseLeave={() => setSopra(0)}>
          {[1, 2, 3, 4, 5].map((n) => (
            <label key={n} className={styles.stellaScelta} onMouseEnter={() => setSopra(n)}>
              <input type="radio" name="voto" value={n} checked={voto === n} onChange={() => setVoto(n)} />
              <Stella riempimento={mostrato >= n ? 1 : 0} dimensione={34} />
              <span className={styles.nascosto}>
                {n} {n === 1 ? 'stella' : 'stelle'}: {SIGNIFICATO[n]}
              </span>
            </label>
          ))}
          <span className={styles.significato} aria-hidden="true">
            {SIGNIFICATO[mostrato]}
          </span>
        </div>
      </fieldset>
      <label htmlFor="testo-voto" className={styles.etichetta}>
        La tua recensione, per chi ci andrà la prossima volta (facoltativo)
      </label>
      <textarea
        id="testo-voto"
        value={testo}
        onChange={(e) => setTesto(e.target.value)}
        maxLength={MAX_TESTO}
        rows={3}
        placeholder="Es. Musica top, un po’ di coda all’ingresso."
      />
      <div className={styles.fondo}>
        <small>
          {testo.length}/{MAX_TESTO}
        </small>
        <div className={styles.azioni}>
          {onAnnulla && (
            <button type="button" className={styles.piccolo} onClick={onAnnulla}>
              Annulla
            </button>
          )}
          <button type="submit" className={styles.invia} disabled={!voto || invia.isPending}>
            {invia.isPending ? 'Pubblico…' : mia ? 'Aggiorna la recensione' : 'Pubblica la recensione'}
          </button>
        </div>
      </div>
      {invia.isError && (
        <p role="alert" className={styles.errore}>
          {invia.error.message}
        </p>
      )}
    </form>
  )
}
