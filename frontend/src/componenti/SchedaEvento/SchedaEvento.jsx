import { Link } from 'react-router'
import { formattaDataOra, formattaPrezzo } from '../../utilita/date.js'
import styles from './SchedaEvento.module.css'

// Un evento nell'elenco: una "scheda" cliccabile.
export default function SchedaEvento({ evento, mostraStato = false }) {
  return (
    <li className={styles.scheda}>
      <Link to={`/eventi/${evento.id}`} className={styles.link}>
        {evento.foto[0] && (
          <img
            src={evento.foto[0].miniatura}
            alt=""
            width="400"
            height="225"
            loading="lazy"
            className={styles.copertina}
          />
        )}
        <p className={styles.quando}>{formattaDataOra(evento.inizio)}</p>
        <h3 className={styles.titolo}>{evento.titolo}</h3>
        <p className={styles.luogo}>
          {evento.luogo} · {evento.indirizzo}
        </p>
        <p className={styles.riga}>
          <span className={styles.prezzo}>{formattaPrezzo(evento.prezzo)}</span>
          {evento.distanzaKm != null && <span>a {evento.distanzaKm.toLocaleString('it-IT')} km</span>}
          {evento.categorie.map((c) => (
            <span key={c.id} className={styles.categoria}>
              {c.nome}
            </span>
          ))}
          {mostraStato && !evento.visibile && <span className={styles.nascosto}>Nascosto</span>}
        </p>
      </Link>
    </li>
  )
}
