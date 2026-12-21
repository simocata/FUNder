import { useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as apiEventi from '../../api/eventi.js'
import { formattaDataOra, formattaPrezzo, quandoInBreve } from '../../utilita/date.js'
import styles from './Vetrina.module.css'

// Come è storta ogni polaroid della pila, dalla prima in poi
const INCLINAZIONI = [2, -7, 6, -3, 9]

// La fascia in cima alla home: a sinistra titolo e ricerca (children), a destra una pila di polaroid da sfogliare.
export default function Vetrina({ children }) {
  const { data, isPending } = useQuery({ queryKey: ['eventi', 'vetrina'], queryFn: () => apiEventi.cercaEventi({ pagina: 0 }) })
  const eventi = (data?.contenuto ?? []).filter((e) => e.foto.length > 0).slice(0, 8)
  const [passo, setPasso] = useState(0) // cresce o cala senza fine: la pila e i pallini girano in tondo
  const [trascinata, setTrascinata] = useState(0) // di quanti pixel è spostata quella in cima
  const [volo, setVolo] = useState(0) // -1 esce a sinistra, 1 a destra
  const [presa, setPresa] = useState(false) // il dito (o il mouse) sta tenendo quella in cima
  const partenza = useRef(null)
  const mosso = useRef(false)
  const n = eventi.length
  const indice = n ? ((passo % n) + n) % n : 0

  function sfoglia(verso = 1) {
    if (volo || n < 2) return
    setVolo(verso)
    setTimeout(() => {
      setPasso((p) => p + 1)
      setVolo(0)
      setTrascinata(0)
    }, 260)
  }

  function lascia() {
    if (partenza.current === null) return
    partenza.current = null
    setPresa(false)
    if (Math.abs(trascinata) > 80) sfoglia(Math.sign(trascinata))
    else setTrascinata(0)
  }

  return (
    <div className={styles.fascia}>
      {eventi.map((e, i) => (
        <img key={e.id} src={e.foto[0].miniatura} alt="" className={styles.alone} data-acceso={i === indice} />
      ))}
      <div className={styles.contenuto}>
        <div className={styles.testo}>
          <h1>Cosa facciamo stasera?</h1>
          <p>Concerti, mercatini, aperitivi: scopri cosa succede vicino a te.</p>
          {children}
        </div>

        {isPending && (
          <div className={styles.lato} aria-hidden="true">
            <div className={styles.segnaposto} />
          </div>
        )}
        {n > 0 && (
          <section aria-label="Prossimi eventi" className={styles.lato}>
            <div className={styles.pila}>
              {eventi.map((e, i) => {
                const posto = (i - indice + n) % n // 0 = in cima
                const inCima = posto === 0
                const x = inCima ? (volo ? volo * 520 : trascinata) : 0
                const giro = inCima ? INCLINAZIONI[0] + x / 18 : INCLINAZIONI[Math.min(posto, 4)]
                return (
                  <Link
                    key={e.id}
                    to={`/eventi/${e.id}`}
                    className={styles.polaroid}
                    data-visibile={posto < 5}
                    data-presa={inCima && presa}
                    style={{ zIndex: n - posto, transform: `translate(${x}px, ${posto * 4}px) rotate(${giro}deg)`, opacity: inCima && volo ? 0 : undefined }}
                    tabIndex={inCima ? 0 : -1}
                    aria-hidden={!inCima}
                    draggable="false"
                    onPointerDown={(ev) => {
                      if (!inCima) return
                      partenza.current = ev.clientX
                      setPresa(true)
                      mosso.current = false
                      ev.currentTarget.setPointerCapture(ev.pointerId)
                    }}
                    onPointerMove={(ev) => {
                      if (partenza.current === null) return
                      const dx = ev.clientX - partenza.current
                      if (Math.abs(dx) > 8) mosso.current = true
                      setTrascinata(dx)
                    }}
                    onPointerUp={lascia}
                    onPointerCancel={lascia}
                    onClick={(ev) => mosso.current && ev.preventDefault()}
                  >
                    <img src={e.foto[0].url} alt="" draggable="false" />
                    <span className={styles.didascalia}>
                      <strong>{e.titolo}</strong>
                      <span>{formattaDataOra(e.inizio)}, {e.luogo}</span>
                      <b>{formattaPrezzo(e.prezzo)}</b>
                    </span>
                    {inCima && <em>{quandoInBreve(e.inizio)}</em>}
                  </Link>
                )
              })}
            </div>
            {/* Pallini senza fine: quello al centro è la foto in cima, gli altri scorrono */}
            <div className={styles.pallini} hidden={n < 2}>
              {[-3, -2, -1, 0, 1, 2, 3].map((o) => {
                const k = passo + o
                const evento = eventi[((k % n) + n) % n]
                return (
                  <button
                    key={k}
                    className={styles.pallino}
                    type="button"
                    style={{ '--o': o }}
                    data-distanza={Math.abs(o)}
                    tabIndex={Math.abs(o) > 2 ? -1 : 0}
                    aria-hidden={Math.abs(o) > 2}
                    aria-current={o === 0}
                    aria-label={`Mostra ${evento.titolo}`}
                    onClick={() => setPasso(k)}
                  />
                )
              })}
            </div>
          </section>
        )}
      </div>
    </div>
  )
}
