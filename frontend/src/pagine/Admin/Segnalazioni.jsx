import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/admin.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import { formattaDataOra } from '../../utilita/date.js'
import styles from './Admin.module.css'

export default function Segnalazioni() {
  const queryClient = useQueryClient()
  const { data, isPending } = useQuery({ queryKey: ['admin', 'segnalazioni'], queryFn: api.segnalazioni })
  const dopo = { onSuccess: () => queryClient.invalidateQueries() }
  const risolvi = useMutation({ mutationFn: api.risolviSegnalazione, ...dopo })
  const visibilita = useMutation({ mutationFn: ({ id, visibile }) => api.impostaVisibilita(id, visibile), ...dopo })
  const errore = risolvi.error || visibilita.error

  return (
    <section aria-label="Segnalazioni">
      {errore && (
        <p role="alert" className={styles.errore}>
          {errore.message}
        </p>
      )}
      {isPending && <p>Carico…</p>}
      {data && data.length === 0 && <p>Nessuna segnalazione da vedere.</p>}
      <ul className={styles.righe}>
        {data?.map((s) => (
          <li key={s.id} className={styles.riga}>
            <div className={styles.testo}>
              <Link to={`/eventi/${s.eventoId}`}>
                <strong>{s.titolo}</strong>
              </Link>
              <span className={styles.etichetta}>{s.motivo}</span>
              {!s.visibile && <span className={styles.etichetta}>Nascosto</span>}
              {s.dettagli && <p className={styles.citazione}>{s.dettagli}</p>}
              <div className={styles.dettaglio}>
                {s.chi ? `da @${s.chi}` : 'da un account cancellato'} · {formattaDataOra(s.creataIl)}
              </div>
            </div>
            <Pulsante variante="secondario" disabled={visibilita.isPending} onClick={() => visibilita.mutate({ id: s.eventoId, visibile: !s.visibile })}>
              {s.visibile ? 'Nascondi evento' : 'Mostra evento'}
            </Pulsante>
            <Pulsante disabled={risolvi.isPending} onClick={() => risolvi.mutate(s.id)}>
              Risolta
            </Pulsante>
          </li>
        ))}
      </ul>
    </section>
  )
}
