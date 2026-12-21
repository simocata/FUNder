import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as apiEventi from '../../api/eventi.js'
import { formattaDataOra, formattaPrezzo, quandoInBreve } from '../../utilita/date.js'
import styles from './Vetrina.module.css'

// Le lampadine di una fila di luminarie: due archi che pendono, da un capo all'altro
const LAMPADINE = Array.from({ length: 28 }, (_, i) => {
  const lungoArco = ((i % 14) + 0.5) / 14
  return { x: ((i + 0.5) / 28) * 100, y: 4 + 4 * lungoArco * (1 - lungoArco) * 26 }
})

// La fascia in cima alla home: a sinistra titolo e ricerca (children), a destra il prossimo evento.
export default function Vetrina({ children }) {
  const { data, isPending } = useQuery({ queryKey: ['eventi', 'vetrina'], queryFn: () => apiEventi.cercaEventi({ pagina: 0 }) })
  const evento = data?.contenuto.find((e) => e.foto.length > 0)

  return (
    <div className={styles.fascia}>
      {/* La foto dell'evento, sfocata, colora tutta la fascia */}
      {evento && <img src={evento.foto[0].url} alt="" className={styles.sfondo} />}
      <div className={styles.luci} aria-hidden="true">
        {LAMPADINE.map((l, i) => (
          <span key={i} style={{ left: `${l.x}%`, top: `${l.y}px`, animationDelay: `${i * 45}ms` }} />
        ))}
      </div>
      <div className={styles.contenuto}>
        <div className={styles.testo}>
          <h1>Cosa facciamo stasera?</h1>
          <p>Concerti, mercatini, aperitivi: scopri cosa succede vicino a te.</p>
          {children}
        </div>
        {isPending && <div className={styles.segnaposto} aria-hidden="true" />}
        {evento && (
          <Link to={`/eventi/${evento.id}`} className={styles.invito}>
            <img src={evento.foto[0].url} alt="" />
            <span className={styles.quando}>{quandoInBreve(evento.inizio)}</span>
            <span className={styles.dettagli}>
              <strong>{evento.titolo}</strong>
              <span>{formattaDataOra(evento.inizio)}</span>
              <span>{evento.luogo}</span>
              <b>{formattaPrezzo(evento.prezzo)}</b>
            </span>
          </Link>
        )}
      </div>
    </div>
  )
}
