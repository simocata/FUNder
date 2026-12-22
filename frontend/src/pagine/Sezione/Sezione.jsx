import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import * as apiEventi from '../../api/eventi.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import { SEZIONI } from '../../sezioni.js'
import NonTrovata from '../NonTrovata/NonTrovata.jsx'
import styles from '../Home/Home.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'
import Segnaposto from '../../componenti/Segnaposto/Segnaposto.jsx'

// Una sezione del sito (Concerti, Mercatini...): gli eventi in programma di quel genere.
export default function Sezione() {
  const { nome } = useParams()
  const sezione = SEZIONI.find((s) => s.indirizzo === nome)
  // Passando a un'altra sezione si riparte dalla prima pagina
  return sezione ? <Elenco key={sezione.indirizzo} sezione={sezione} /> : <NonTrovata />
}

function Elenco({ sezione }) {
  useTitolo(sezione.titolo)
  const [pagina, setPagina] = useState(0)
  const { data, isPending, isError, isFetching, refetch } = useQuery({
    queryKey: ['eventi', { sezione: sezione.indirizzo, pagina }],
    queryFn: () => apiEventi.cercaEventi({ categorie: sezione.categorie, pagina }),
    placeholderData: keepPreviousData,
  })
  const eventi = data?.contenuto ?? []

  return (
    <main>
      <div className={styles.pagina}>
        <h1>{sezione.titolo}</h1>
        {isPending && <Segnaposto />}
        {isError && (
          <p role="alert" className={styles.errore}>
            Non riesco a caricare gli eventi.{' '}
            <button type="button" onClick={() => refetch()}>
              Riprova
            </button>
          </p>
        )}
        {data && eventi.length === 0 && (
          <div className={styles.vuoto}>
            <p className={styles.vuotoTitolo}>Per ora non c’è niente in programma</p>
            <p>
              Torna tra qualche giorno, oppure <Link to="/">guarda tutti gli eventi</Link>. Organizzi qualcosa?{' '}
              <Link to="/eventi/nuovo">Pubblicalo tu</Link>.
            </p>
          </div>
        )}
        {eventi.length > 0 && (
          <ul className={styles.elenco} aria-busy={isFetching}>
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
