import { useEffect, useState } from 'react'
import Finestra from '../Finestra/Finestra.jsx'
import styles from './Galleria.module.css'

// Le foto dell'evento: toccandone una si apre a tutto schermo, e si scorre con le frecce (anche da tastiera).
export default function Galleria({ foto, titolo }) {
  const [aperta, setAperta] = useState(null) // indice della foto aperta

  useEffect(() => {
    if (aperta === null) return
    function tasto(e) {
      if (e.key === 'ArrowRight') setAperta((i) => (i + 1) % foto.length)
      if (e.key === 'ArrowLeft') setAperta((i) => (i - 1 + foto.length) % foto.length)
    }
    document.addEventListener('keydown', tasto)
    return () => document.removeEventListener('keydown', tasto)
  }, [aperta, foto.length])

  if (foto.length === 0) return null
  return (
    <>
      <ul className={styles.galleria} aria-label="Foto dell'evento">
        {foto.map((f, i) => (
          <li key={f.id}>
            <button type="button" className={styles.apri} onClick={() => setAperta(i)} aria-label={`Ingrandisci la foto ${i + 1}`}>
              <img src={i === 0 ? f.url : f.miniatura} alt={`Foto ${i + 1} di ${titolo}`} className={styles.foto} />
            </button>
          </li>
        ))}
      </ul>
      <Finestra aperta={aperta !== null} onChiudi={() => setAperta(null)} titolo={`Foto di ${titolo}`} larga scura>
        {aperta !== null && (
          <figure className={styles.grande}>
            <img src={foto[aperta].url} alt={`Foto ${aperta + 1} di ${titolo}`} />
            {foto.length > 1 && (
              <figcaption>
                <button type="button" onClick={() => setAperta((aperta - 1 + foto.length) % foto.length)} aria-label="Foto precedente">
                  ‹
                </button>
                <span>
                  {aperta + 1} di {foto.length}
                </span>
                <button type="button" onClick={() => setAperta((aperta + 1) % foto.length)} aria-label="Foto successiva">
                  ›
                </button>
              </figcaption>
            )}
          </figure>
        )}
      </Finestra>
    </>
  )
}
