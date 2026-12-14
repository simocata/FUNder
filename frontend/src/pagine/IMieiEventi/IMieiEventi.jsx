import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import styles from '../Home/Home.module.css'

export default function IMieiEventi() {
  const [pagina, setPagina] = useState(0)
  const { data, isPending, isError, refetch } = useQuery({
    queryKey: ['mieiEventi', pagina],
    queryFn: () => api.mieiEventi(pagina),
    placeholderData: keepPreviousData,
  })

  return (
    <main className={styles.pagina}>
      <h1>I miei eventi</h1>
      <p>
        <Link to="/eventi/nuovo" className={styles.pubblica}>
          + Pubblica un evento
        </Link>
      </p>
      {isPending && <p>Carico i tuoi eventi…</p>}
      {isError && (
        <p role="alert" className={styles.errore}>
          Non riesco a caricarli.{' '}
          <button type="button" onClick={() => refetch()}>
            Riprova
          </button>
        </p>
      )}
      {data && data.contenuto.length === 0 && <p className={styles.vuoto}>Non hai ancora pubblicato nessun evento.</p>}
      {data && data.contenuto.length > 0 && (
        <ul className={styles.elenco}>
          {data.contenuto.map((evento) => (
            <SchedaEvento key={evento.id} evento={evento} mostraStato />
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
    </main>
  )
}
