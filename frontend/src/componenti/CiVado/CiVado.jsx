import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import styles from './CiVado.module.css'

const SCELTE = [
  ['SI', 'Ci vado'],
  ['FORSE', 'Forse'],
  ['NO', 'Non posso'],
]
const SEI_ORE = 6 * 60 * 60 * 1000

// Il sondaggio "chi viene?": tre risposte, i numeri per tutti e, per chi organizza, l'elenco dei nomi.
export default function CiVado({ evento }) {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const chiave = ['partecipazione', String(evento.id), utente?.username]

  const { data } = useQuery({ queryKey: chiave, queryFn: () => api.partecipazione(evento.id), enabled: evento.chiediPartecipazione })
  const cambia = useMutation({
    mutationFn: ({ risposta }) => (risposta ? api.rispondi(evento.id, risposta) : api.ritira(evento.id)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['partecipazione', String(evento.id)] }),
  })

  if (!evento.chiediPartecipazione || !data) return null
  const termine = new Date(evento.fine ?? new Date(evento.inizio).getTime() + SEI_ORE)
  const finito = termine < new Date()

  function scegli(risposta) {
    if (!utente) return navigate('/accedi')
    // Cliccando di nuovo la propria risposta, la si toglie
    cambia.mutate({ risposta: data.mia === risposta ? null : risposta })
  }

  return (
    <section className={styles.civado} aria-label="Chi viene">
      <h2>Chi viene?</h2>
      {!finito && (
        <div className={styles.scelte} role="group" aria-label="La tua risposta">
          {SCELTE.map(([valore, etichetta]) => (
            <button key={valore} type="button" className={styles.scelta} aria-pressed={data.mia === valore} disabled={cambia.isPending} onClick={() => scegli(valore)}>
              {etichetta}
            </button>
          ))}
        </div>
      )}
      <p className={styles.numeri} aria-live="polite">
        <strong>{data.vanno}</strong> {data.vanno === 1 ? 'persona ci va' : 'persone ci vanno'}
        {data.forse > 0 && <> · {data.forse} forse</>}
      </p>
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
