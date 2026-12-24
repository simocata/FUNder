import { Link } from 'react-router'
import { tempoFa } from '../../utilita/date.js'
import Avatar from '../Avatar/Avatar.jsx'
import Stelle from '../Stelle/Stelle.jsx'
import Riepilogo from './Riepilogo.jsx'
import styles from './Recensioni.module.css'
import { useVotiProfilo } from './useVotiProfilo.js'

// Nell'intestazione del profilo: «★ 4,6 · 12 recensioni», porta alla sezione qui sotto.
export function MediaProfilo({ username, classe }) {
  const { data } = useVotiProfilo(username)
  if (!data || data.riepilogo.totale === 0) return null
  const { media, totale } = data.riepilogo
  return (
    <a href="#voti-profilo" className={classe}>
      <Stelle valore={media} dimensione={14} />{' '}
      <strong>{media.toLocaleString('it-IT', { minimumFractionDigits: 1, maximumFractionDigits: 1 })}</strong>{' '}
      · {totale === 1 ? '1 recensione' : `${totale} recensioni`}
    </a>
  )
}

// In fondo al profilo: media delle recensioni ai suoi eventi e le ultime scritte.
export default function VotiProfilo({ username }) {
  const { data } = useVotiProfilo(username)
  if (!data || data.riepilogo.totale === 0) return null
  return (
    <section id="voti-profilo" className={styles.sezione} aria-labelledby="titolo-voti-profilo">
      <h2 id="titolo-voti-profilo">Recensioni ai suoi eventi</h2>
      <Riepilogo riepilogo={data.riepilogo} />
      {data.ultime.length > 0 && (
        <ul className={styles.elenco}>
          {data.ultime.map((r) => (
            <li key={`${r.evento.id}-${r.autore.username}`} className={styles.recensione}>
              <div className={styles.testa}>
                <Link to={`/@${r.autore.username}`} className={styles.autore}>
                  <Avatar foto={r.autore.foto} dimensione={32} />
                  <strong>{r.autore.nome || `@${r.autore.username}`}</strong>
                </Link>
                <span className={styles.quando}>{tempoFa(r.quando)}</span>
              </div>
              <Stelle valore={r.voto} dimensione={15} />
              <p className={styles.testo}>{r.testo}</p>
              <Link to={`/eventi/${r.evento.id}#recensioni`} className={styles.quando}>
                su «{r.evento.titolo}»
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
