import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import styles from '../Home/Home.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'
import Segnaposto from '../../componenti/Segnaposto/Segnaposto.jsx'

// Gli eventi a cui ho messo il cuore.
export default function Preferiti() {
  useTitolo('Preferiti')
  const [pagina, setPagina] = useState(0)
  const { data, isPending, isError } = useQuery({
    queryKey: ['preferiti', 'elenco', pagina],
    queryFn: () => api.preferiti(pagina),
    placeholderData: keepPreviousData,
  })
  const eventi = data?.contenuto ?? []

  return (
    <main>
      <div className={styles.pagina}>
        <h1>I miei preferiti</h1>
        {isPending && <Segnaposto />}
        {isError && (
          <p role="alert" className={styles.errore}>
            Non riesco a caricare i preferiti.
          </p>
        )}
        {data && eventi.length === 0 && (
          <div className={styles.vuoto}>
            <p className={styles.vuotoTitolo}>Ancora nessun preferito</p>
            <p>Tocca il cuore su un evento che ti piace: lo ritrovi qui, e il giorno prima ti mandiamo un promemoria.</p>
            <p>
              <Link to="/">Scopri gli eventi</Link>
            </p>
          </div>
        )}
        {eventi.length > 0 && (
          <ul className={styles.elenco}>
            {eventi.map((evento) => (
              <SchedaEvento key={evento.id} evento={evento} />
            ))}
          </ul>
        )}
        {data && data.totalePagine > 1 && (
          <nav className={styles.pagine} aria-label="Pagine">
            <Pulsante variante="secondario" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>
              ← Prima
            </Pulsante>
            <span>
              Pagina {data.pagina + 1} di {data.totalePagine}
            </span>
            <Pulsante variante="secondario" disabled={pagina + 1 >= data.totalePagine} onClick={() => setPagina(pagina + 1)}>
              Dopo →
            </Pulsante>
          </nav>
        )}
      </div>
    </main>
  )
}
