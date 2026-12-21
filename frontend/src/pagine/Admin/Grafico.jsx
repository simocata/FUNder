import { useEffect, useRef, useState } from 'react'
import styles from './Panoramica.module.css'

const ALTEZZA = 220
const MARGINE = { su: 10, giu: 24, sx: 36, dx: 8 }
const breve = (iso) => new Date(iso).toLocaleDateString('it-IT', { day: 'numeric', month: 'short' })

// Andamento di un numero giorno per giorno: linea con area, e il valore del giorno sotto il puntatore.
export default function Grafico({ punti, nome }) {
  const contenitore = useRef(null)
  const [larghezza, setLarghezza] = useState(600)
  const [indice, setIndice] = useState(null)

  useEffect(() => {
    const osservatore = new ResizeObserver(([voce]) => setLarghezza(voce.contentRect.width))
    osservatore.observe(contenitore.current)
    return () => osservatore.disconnect()
  }, [])

  // La scala finisce su un numero tondo, diviso in quattro
  const massimo = Math.max(...punti.map((p) => p.valore), 4)
  const passo = [1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000].find((s) => s * 4 >= massimo) ?? Math.ceil(massimo / 4)
  const cima = passo * 4
  const w = larghezza - MARGINE.sx - MARGINE.dx
  const h = ALTEZZA - MARGINE.su - MARGINE.giu
  const x = (i) => MARGINE.sx + (punti.length === 1 ? 0 : (i / (punti.length - 1)) * w)
  const y = (v) => MARGINE.su + h - (v / cima) * h
  const linea = punti.map((p, i) => `${x(i)},${y(p.valore)}`).join(' ')
  const scelto = indice === null ? null : punti[indice]

  function muovi(e) {
    const posizione = e.clientX - e.currentTarget.getBoundingClientRect().left - MARGINE.sx
    setIndice(Math.min(punti.length - 1, Math.max(0, Math.round((posizione / w) * (punti.length - 1)))))
  }

  return (
    <div ref={contenitore} className={styles.grafico}>
      <svg width={larghezza} height={ALTEZZA} role="img" aria-label={`${nome} giorno per giorno`} onPointerMove={muovi} onPointerDown={muovi} onPointerLeave={() => setIndice(null)}>
        {[0, 1, 2, 3, 4].map((n) => (
          <g key={n}>
            <line x1={MARGINE.sx} x2={larghezza - MARGINE.dx} y1={y(n * passo)} y2={y(n * passo)} className={styles.griglia} />
            <text x={MARGINE.sx - 8} y={y(n * passo) + 4} textAnchor="end" className={styles.asse}>
              {(n * passo).toLocaleString('it-IT')}
            </text>
          </g>
        ))}
        {[0, Math.floor((punti.length - 1) / 2), punti.length - 1].map((i, n) => (
          <text key={n} x={x(i)} y={ALTEZZA - 6} textAnchor={['start', 'middle', 'end'][n]} className={styles.asse}>
            {breve(punti[i].giorno)}
          </text>
        ))}
        <polygon points={`${x(0)},${y(0)} ${linea} ${x(punti.length - 1)},${y(0)}`} className={styles.area} />
        <polyline points={linea} className={styles.linea} />
        {scelto && (
          <>
            <line x1={x(indice)} x2={x(indice)} y1={MARGINE.su} y2={MARGINE.su + h} className={styles.mirino} />
            <circle cx={x(indice)} cy={y(scelto.valore)} r="5" className={styles.punto} />
          </>
        )}
      </svg>
      {scelto && (
        <div className={styles.fumetto} style={{ left: Math.min(Math.max(x(indice), 60), larghezza - 60) }} role="status">
          <strong>{scelto.valore.toLocaleString('it-IT')}</strong> {breve(scelto.giorno)}
        </div>
      )}
      <details className={styles.tabella}>
        <summary>Vedi i numeri in tabella</summary>
        <table>
          <thead>
            <tr>
              <th scope="col">Giorno</th>
              <th scope="col">{nome}</th>
            </tr>
          </thead>
          <tbody>
            {punti.toReversed().map((p) => (
              <tr key={p.giorno}>
                <td>{breve(p.giorno)}</td>
                <td>{p.valore.toLocaleString('it-IT')}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  )
}
