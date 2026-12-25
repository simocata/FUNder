import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Avatar from '../Avatar/Avatar.jsx'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import SeguitiCiVanno from '../SeguitiCiVanno/SeguitiCiVanno.jsx'
import styles from './ChiCiVa.module.css'

// "12 persone ci vanno" (a evento finito "c'erano"), con le facce di chi ha scelto di farsi vedere (Impostazioni → Privacy).
export default function ChiCiVa({ idEvento, finito = false }) {
  const { utente } = useAutenticazione()
  // Da loggati la risposta comprende anche le persone che seguo: la chiave cambia con l'utente
  const richiesta = useQuery({ queryKey: ['chi-ci-va', String(idEvento), utente?.username], queryFn: () => api.chiCiVa(idEvento) })
  const { data } = richiesta
  if (!data && richiesta.isError) return <ErroreCaricamento query={richiesta} cosa="chi ci va" />
  if (!data || data.totale === 0) return null
  const altri = data.totale - data.persone.length
  return (
    <div className={styles.chiCiVa}>
      {data.persone.length > 0 && (
        <ul className={styles.facce} aria-label={finito ? "Alcune persone che c'erano" : 'Alcune persone che ci vanno'}>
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
        <strong>{finito ? (data.totale === 1 ? "C'era 1 persona" : `C'erano ${data.totale} persone`) : data.totale === 1 ? '1 persona ci va' : `${data.totale} persone ci vanno`}</strong>
        {data.persone.length > 0 && altri > 0 && <span> (e altre {altri})</span>}
      </p>
      <SeguitiCiVanno persone={data.seguiti ?? []} grande finito={finito} />
    </div>
  )
}
