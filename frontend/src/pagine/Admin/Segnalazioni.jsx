import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/admin.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import Stelle from '../../componenti/Stelle/Stelle.jsx'
import { formattaDataOra } from '../../utilita/date.js'
import styles from './Admin.module.css'

const COSA = { EVENTO: 'Evento', COMMENTO: 'Commento', RECENSIONE: 'Recensione' }

export default function Segnalazioni() {
  const queryClient = useQueryClient()
  const richiesta = useQuery({ queryKey: ['admin', 'segnalazioni'], queryFn: api.segnalazioni })
  const { data, isPending } = richiesta
  const dopo = { onSuccess: () => queryClient.invalidateQueries() }
  const risolvi = useMutation({ mutationFn: api.risolviSegnalazione, ...dopo })
  const visibilita = useMutation({ mutationFn: ({ id, visibile }) => api.impostaVisibilita(id, visibile), ...dopo })
  const togli = useMutation({ mutationFn: api.togliContenuto, ...dopo })
  const errore = risolvi.error || visibilita.error || togli.error

  return (
    <section aria-label="Segnalazioni">
      {errore && (
        <p role="alert" className={styles.errore}>
          {errore.message}
        </p>
      )}
      {isPending && <p>Carico…</p>}
      {!data && richiesta.isError && <ErroreCaricamento query={richiesta} cosa="le segnalazioni" />}
      {data && data.length === 0 && <p>Nessuna segnalazione da vedere.</p>}
      <ul className={styles.righe}>
        {data?.map((s) => (
          <li key={s.id} className={styles.riga}>
            <div className={styles.testo}>
              <span className={styles.etichetta}>{COSA[s.tipo]}</span>{' '}
              <Link to={`/eventi/${s.eventoId}${s.tipo === 'COMMENTO' ? '#commenti' : s.tipo === 'RECENSIONE' ? '#recensioni' : ''}`}>
                <strong>{s.titolo}</strong>
              </Link>
              <span className={styles.etichetta}>{s.motivo}</span>
              {!s.visibile && <span className={styles.etichetta}>Nascosto</span>}
              {s.tipo !== 'EVENTO' && (
                <div className={styles.citazione}>
                  <div className={styles.dettaglio}>
                    {s.tipo === 'COMMENTO' ? 'Commento' : 'Recensione'} di @{s.autore}
                  </div>
                  {s.voto != null && <Stelle valore={s.voto} dimensione={14} />}
                  {s.contenuto && <p>{s.contenuto}</p>}
                </div>
              )}
              {s.dettagli && <p className={styles.citazione}>Motivo spiegato: {s.dettagli}</p>}
              <div className={styles.dettaglio}>
                {s.chi ? `da @${s.chi}` : 'da un account cancellato'} · {formattaDataOra(s.creataIl)}
              </div>
            </div>
            {s.tipo === 'EVENTO' ? (
              <Pulsante variante="secondario" disabled={visibilita.isPending} onClick={() => visibilita.mutate({ id: s.eventoId, visibile: !s.visibile })}>
                {s.visibile ? 'Nascondi evento' : 'Mostra evento'}
              </Pulsante>
            ) : (
              <Pulsante
                variante="secondario"
                disabled={togli.isPending}
                onClick={() => {
                  const cosa = s.tipo === 'COMMENTO' ? 'il commento' : 'la recensione'
                  if (window.confirm(`Vuoi togliere ${cosa} di @${s.autore}? Gli arriverà un avviso.`)) togli.mutate(s.id)
                }}
              >
                {s.tipo === 'COMMENTO' ? 'Togli il commento' : 'Togli la recensione'}
              </Pulsante>
            )}
            <Pulsante disabled={risolvi.isPending} onClick={() => risolvi.mutate(s.id)}>
              Risolta
            </Pulsante>
          </li>
        ))}
      </ul>
    </section>
  )
}
