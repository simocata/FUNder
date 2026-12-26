import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/eventi.js'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import SchedaEvento from '../SchedaEvento/SchedaEvento.jsx'
import styles from './EventiSimili.module.css'

// In fondo a un evento: altri in programma delle stesse categorie.
export default function EventiSimili({ idEvento }) {
  const richiesta = useQuery({ queryKey: ['eventi', 'simili', String(idEvento)], queryFn: () => api.eventiSimili(idEvento)})
  const { data } = richiesta
  if (!data && richiesta.isError) return <ErroreCaricamento query={richiesta} cosa="gli eventi simili" />
  if (!data || data.length === 0) return null
  return (
    <section className={styles.simili} aria-labelledby="titolo-simili">
      <h2 id="titolo-simili">Ti potrebbero piacere</h2>
      <ul className={styles.elenco}>
        {data.map((evento) => (
          <SchedaEvento key={evento.id} evento={evento} />
        ))}
      </ul>
    </section>
  )
}
