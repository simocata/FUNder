import { Link } from 'react-router'
import { formattaDataOra, formattaPrezzo, giornoEMese } from '../../utilita/date.js'
import Cuore from '../Cuore/Cuore.jsx'
import Statistiche from '../Cuore/Statistiche.jsx'
import styles from './SchedaEvento.module.css'

// Un evento nell'elenco: una "scheda" cliccabile.
export default function SchedaEvento({ evento, mostraStato = false }) {
  const { giorno, mese } = giornoEMese(evento.inizio)
  return (
    <li className={styles.scheda}>
      <Link to={`/eventi/${evento.id}`} className={styles.link}>
        <div className={styles.media}>
          {evento.foto[0] && (
            <div className={styles.ritaglio}>
              <img src={evento.foto[0].miniatura} alt="" width="400" height="267" loading="lazy" className={styles.copertina} />
            </div>
          )}
          {/* Ripete la data scritta sotto: per chi usa un lettore di schermo è nascosta */}
          <div className={styles.data} aria-hidden="true">
            <strong>{giorno}</strong>
            <span>{mese}</span>
          </div>
        </div>
        <div className={styles.corpo}>
          <h3 className={styles.titolo}>{evento.titolo}</h3>
          <p className={styles.quando}>{formattaDataOra(evento.inizio)}</p>
          <p className={styles.luogo}>
            {evento.luogo}
            {evento.distanzaKm != null && ` (a ${evento.distanzaKm.toLocaleString('it-IT')} km)`}
          </p>
          <p className={styles.riga}>
            <span className={styles.prezzo}>{formattaPrezzo(evento.prezzo)}</span>
            {evento.categorie.map((c) => (
              <span key={c.id} className={styles.categoria}>
                {c.nome}
              </span>
            ))}
            {mostraStato && !evento.visibile && <span className={styles.nascosto}>Nascosto</span>}
          </p>
          <div className={styles.fondo}>
            <Statistiche evento={evento} />
            <span className={styles.freccia} aria-hidden="true">
              →
            </span>
          </div>
        </div>
      </Link>
      {/* Fuori dal link: un pulsante dentro un link non si può usare bene */}
      <Cuore evento={evento} className={styles.cuore} />
    </li>
  )
}
