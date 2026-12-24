import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { tempoFa } from '../../utilita/date.js'
import Avatar from '../Avatar/Avatar.jsx'
import Stelle, { Stella } from '../Stelle/Stelle.jsx'
import Riepilogo from './Riepilogo.jsx'
import styles from './ComEAndata.module.css'

const MAX_TESTO = 500
const SIGNIFICATO = ['', 'Male', 'Così così', 'Bene', 'Molto bene', 'Benissimo']

// «Com'è andata?»: dopo l'evento chi c'era lascia un voto da 1 a 5, tutti vedono media e commenti.
export default function ComEAndata({ evento, mio }) {
  const { utente } = useAutenticazione()
  const queryClient = useQueryClient()
  const { hash } = useLocation()
  const chiave = ['recensioni', evento.id, utente?.username ?? null]
  const { data } = useQuery({ queryKey: chiave, queryFn: () => api.recensioni(evento.id) })
  const [modifico, setModifico] = useState(false)

  // Dall'avviso «Com'è andata?» (/eventi/1#com-e-andata) si arriva direttamente qui
  useEffect(() => {
    if (data && hash === '#com-e-andata') document.getElementById('com-e-andata')?.scrollIntoView({ block: 'start' })
  }, [data, hash])

  const aggiorna = (nuove) => {
    queryClient.setQueryData(chiave, nuove)
    queryClient.invalidateQueries({ queryKey: ['recensioni-profilo', evento.organizzatore.username] })
  }
  const togli = useMutation({
    mutationFn: () => api.togliVoto(evento.id),
    onSuccess: (nuove) => {
      aggiorna(nuove)
      mostraMessaggio('Voto tolto')
    },
    onError: (errore) => mostraMessaggio(errore.message),
  })

  if (!data || (!data.finito && data.riepilogo.totale === 0)) return null
  const { riepilogo, elenco, mia, possoVotare } = data
  const altri = elenco.filter((r) => !r.mia)

  return (
    <section id="com-e-andata" className={styles.sezione} aria-labelledby="titolo-com-e-andata">
      <h2 id="titolo-com-e-andata">Com’è andata?</h2>

      {riepilogo.totale > 0 ? (
        <Riepilogo riepilogo={riepilogo} />
      ) : (
        <p className={styles.nota}>{mio ? 'Ancora nessun voto: arriverà da chi c’era.' : 'Ancora nessun voto.'}</p>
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
          <p className={styles.etichetta}>Il tuo voto</p>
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
                if (window.confirm('Vuoi togliere il tuo voto?')) togli.mutate()
              }}
            >
              Togli il voto
            </button>
          </div>
        </div>
      )}
      {!utente && data.finito && (
        <p className={styles.nota}>
          Ci sei stato?{' '}
          <Link to="/accedi" state={{ da: `/eventi/${evento.id}#com-e-andata` }}>
            Accedi
          </Link>{' '}
          per lasciare un voto.
        </p>
      )}
      {utente && !mio && !possoVotare && !mia && data.finito && (
        <p className={styles.nota}>Votano le persone che si erano iscritte o avevano risposto «Ci vado», fino a 30 giorni dopo.</p>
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
            </li>
          ))}
        </ul>
      )}
    </section>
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
      mostraMessaggio(mia ? 'Voto aggiornato' : 'Grazie! Il tuo voto è pubblicato')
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
        <legend className={styles.etichetta}>{mia ? 'Cambia il tuo voto' : 'C’eri: quante stelle gli dai?'}</legend>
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
        Due righe per chi ci andrà la prossima volta (facoltativo)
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
            {invia.isPending ? 'Pubblico…' : mia ? 'Aggiorna il voto' : 'Pubblica il voto'}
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
