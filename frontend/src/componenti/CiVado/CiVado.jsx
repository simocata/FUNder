import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { eventoFinito } from '../../utilita/date.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import RimandaConferma from '../RimandaConferma/RimandaConferma.jsx'
import styles from './CiVado.module.css'

const SCELTE = [
  ['SI', 'Ci vado', 'vanno'],
  ['FORSE', 'Forse', 'forse'],
  ['NO', 'Non posso', 'non'],
]

// Il sondaggio "chi viene?": tre risposte, i numeri per tutti e, per chi organizza, l'elenco dei nomi.
export default function CiVado({ evento }) {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const ritorno = useRitorno()
  const queryClient = useQueryClient()
  const chiave = ['partecipazione', String(evento.id), utente?.username]

  const richiesta = useQuery({ queryKey: chiave, queryFn: () => api.partecipazione(evento.id), enabled: evento.chiediPartecipazione })
  const { data } = richiesta
  const cambia = useMutation({
    mutationFn: ({ risposta }) => (risposta ? api.rispondi(evento.id, risposta) : api.ritira(evento.id)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['partecipazione', String(evento.id)] }),
  })

  if (!evento.chiediPartecipazione) return null
  if (!data) return richiesta.isError ? <ErroreCaricamento query={richiesta} cosa="il sondaggio «Chi viene?»" /> : null
  const finito = eventoFinito(evento)
  const totale = data.vanno + data.forse + data.non
  // Chi aveva già risposto può ancora togliere la risposta
  const daConfermare = Boolean(utente) && !utente.emailVerificata && !finito

  function scegli(risposta) {
    if (!utente) return navigate('/accedi', { state: ritorno })
    // Cliccando di nuovo la propria risposta, la si toglie
    cambia.mutate({ risposta: data.mia === risposta ? null : risposta })
  }

  return (
    <section className={styles.civado} aria-label="Chi viene">
      <h2>{finito ? 'Chi aveva risposto' : 'Chi viene?'}</h2>
      <ul className={styles.opzioni}>
        {SCELTE.map(([valore, etichetta, chiave]) => {
          const numero = data[chiave]
          const percento = totale === 0 ? 0 : Math.round((numero / totale) * 100)
          return (
            <li key={valore}>
              <button type="button" className={styles.opzione} aria-pressed={data.mia === valore} disabled={finito || cambia.isPending || (daConfermare && data.mia !== valore)} onClick={() => scegli(valore)}>
                <span className={styles.barra} style={{ width: `${percento}%` }} aria-hidden="true" />
                <span className={styles.spunta} aria-hidden="true" />
                <span className={styles.testo}>{etichetta}</span>
                <span className={styles.percento}>
                  {percento}% <small>({numero})</small>
                </span>
              </button>
            </li>
          )
        })}
      </ul>
      <p className={styles.numeri} aria-live="polite">
        {totale === 0 ? 'Ancora nessuna risposta' : `${totale} ${totale === 1 ? 'risposta' : 'risposte'}`}
        {finito && ' · sondaggio chiuso'}
      </p>
      {daConfermare && (
        <p role="status" className={styles.daConfermare}>
          Per rispondere conferma prima la tua email: ti abbiamo scritto un link a <strong>{utente.email}</strong>.{' '}
          <RimandaConferma />
        </p>
      )}
      {cambia.isError && <p role="alert">{cambia.error.message}</p>}
      {data.partecipanti && (
        <details className={styles.elenco}>
          <summary>Chi ha risposto ({data.partecipanti.length})</summary>
          {data.partecipanti.length === 0 ? (
            <p>Ancora nessuno.</p>
          ) : (
            <ul>
              {data.partecipanti.map((p) => (
                <li key={p.username}>
                  <Link to={`/@${p.username}`}>{p.nome || `@${p.username}`}</Link>
                  <span>{p.risposta === 'SI' ? 'Ci va' : 'Forse'}</span>
                </li>
              ))}
            </ul>
          )}
        </details>
      )}
    </section>
  )
}
