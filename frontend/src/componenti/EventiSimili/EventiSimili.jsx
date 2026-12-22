import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/eventi.js'
import SchedaEvento from '../SchedaEvento/SchedaEvento.jsx'
import styles from './EventiSimili.module.css'

// In fondo a un evento: altri in programma delle stesse categorie.
export default function EventiSimili({ idEvento }) {
  const { data } = useQuery({ queryKey: ['eventi', 'simili', String(idEvento)], queryFn: () => api.eventiSimili(idEvento), retry: false })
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
