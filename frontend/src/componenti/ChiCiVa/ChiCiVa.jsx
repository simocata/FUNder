import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import Avatar from '../Avatar/Avatar.jsx'
import styles from './ChiCiVa.module.css'

// "12 persone ci vanno", con le facce di chi ha scelto di farsi vedere (Impostazioni → Privacy).
export default function ChiCiVa({ idEvento }) {
  const { data } = useQuery({ queryKey: ['chi-ci-va', String(idEvento)], queryFn: () => api.chiCiVa(idEvento) })
  if (!data || data.totale === 0) return null
  const altri = data.totale - data.persone.length
  return (
    <div className={styles.chiCiVa}>
      {data.persone.length > 0 && (
        <ul className={styles.facce} aria-label="Alcune persone che ci vanno">
          {data.persone.map((p) => (
            <li key={p.username}>
              <Link to={`/@${p.username}`} title={p.nome || `@${p.username}`}>
                <Avatar foto={p.foto} dimensione={34} />
                <span className={styles.nascostoAgliOcchi}>{p.nome || `@${p.username}`}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      <p>
        <strong>{data.totale === 1 ? '1 persona ci va' : `${data.totale} persone ci vanno`}</strong>
        {data.persone.length > 0 && altri > 0 && <span> (e altre {altri})</span>}
      </p>
    </div>
  )
}
