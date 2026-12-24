import { Link } from 'react-router'
import { eventoFinito, formattaDataOra, formattaPrezzo, giornoEMese } from '../../utilita/date.js'
import Cuore from '../Cuore/Cuore.jsx'
import Statistiche from '../Cuore/Statistiche.jsx'
import { etichetteEvento } from '../../utilita/etichette.js'
import { copia } from '../../utilita/messaggi.js'
import SeguitiCiVanno from '../SeguitiCiVanno/SeguitiCiVanno.jsx'
import { useSeguitiCiVanno } from '../SeguitiCiVanno/useSeguitiCiVanno.js'
import styles from './SchedaEvento.module.css'

// Un evento nell'elenco: una "scheda" cliccabile.
export default function SchedaEvento({ evento, mostraStato = false }) {
  const { giorno, mese } = giornoEMese(evento.inizio)
  const etichette = etichetteEvento(evento)
  const seguiti = useSeguitiCiVanno()(evento.id)
  return (
    <li className={styles.scheda}>
      <Link to={`/eventi/${evento.id}`} className={styles.link}>
        <div className={styles.media}>
          {evento.foto[0] && (
            <div className={styles.ritaglio}>
              <img src={evento.foto[0].miniatura} alt="" width="400" height="267" loading="lazy" className={styles.copertina} />
            </div>
          )}
          {etichette.length > 0 && (
            <ul className={styles.etichette} aria-label="Da sapere">
              {etichette.map((e) => (
                <li key={e.testo} className={styles[e.tipo]}>
                  {e.testo}
                </li>
              ))}
            </ul>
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
          <SeguitiCiVanno persone={seguiti} finito={eventoFinito(evento)} />
          <div className={styles.fondo}>
            <Statistiche evento={evento} finito={eventoFinito(evento)} />
            <span className={styles.freccia} aria-hidden="true">
              →
            </span>
          </div>
        </div>
      </Link>
      {/* Fuori dal link: un pulsante dentro un link non si può usare bene */}
      <Cuore evento={evento} className={styles.cuore} />
      <button
        type="button"
        className={styles.copia}
        aria-label={`Copia il link: ${evento.titolo}`}
        title="Copia il link"
        onClick={() => copia(`${window.location.origin}/condividi/${evento.id}`)}
      >
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7" />
          <path d="M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7" />
        </svg>
      </button>
    </li>
  )
}
