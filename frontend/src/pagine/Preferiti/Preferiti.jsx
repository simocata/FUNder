import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/eventi.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import styles from '../Home/Home.module.css'
import mieiStili from './Preferiti.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'
import Segnaposto from '../../componenti/Segnaposto/Segnaposto.jsx'

const SCHEDE = [
  ['in-arrivo', 'In arrivo'],
  ['passati', 'Già passati'],
]

// Gli eventi a cui ho messo il cuore, divisi in «In arrivo» (prima i più vicini) e «Già passati» (prima i più recenti).
export default function Preferiti() {
  useTitolo('Preferiti')
  const [quando, setQuando] = useState('in-arrivo')
  const [pagina, setPagina] = useState(0)
  const richiesta = useQuery({
    queryKey: ['preferiti', 'elenco', quando, pagina],
    queryFn: () => api.preferiti(pagina, quando),
    placeholderData: keepPreviousData,
  })
  const { data, isPending, isError } = richiesta
  // Solo per il numero sull'altra scheda
  const altra = quando === 'in-arrivo' ? 'passati' : 'in-arrivo'
  const { data: datiAltra } = useQuery({
    queryKey: ['preferiti', 'elenco', altra, 0],
    queryFn: () => api.preferiti(0, altra),
  })
  const totale = (chiave) => (chiave === quando ? data : datiAltra)?.totaleElementi
  const eventi = data?.contenuto ?? []
  const passati = quando === 'passati'

  return (
    <main>
      <div className={styles.pagina}>
        <h1>I miei preferiti</h1>
        <div className={mieiStili.schede} role="group" aria-label="Quali preferiti">
          {SCHEDE.map(([chiave, nome]) => (
            <button
              key={chiave}
              type="button"
              className={mieiStili.scheda}
              aria-pressed={quando === chiave}
              onClick={() => {
                setQuando(chiave)
                setPagina(0)
              }}
            >
              {nome}
              {totale(chiave) > 0 && <span className={mieiStili.numero}>{totale(chiave)}</span>}
            </button>
          ))}
        </div>
        {isPending && <Segnaposto />}
        {isError && <ErroreCaricamento query={richiesta} cosa="i preferiti" />}
        {data && eventi.length === 0 && passati && (
          <div className={styles.vuoto}>
            <p className={styles.vuotoTitolo}>Nessun preferito già passato</p>
            <p>Qui ritrovi gli eventi salvati dopo che sono finiti, per ricordarti dove sei stato.</p>
          </div>
        )}
        {data && eventi.length === 0 && !passati && (
          <div className={styles.vuoto}>
            <p className={styles.vuotoTitolo}>{totale('passati') > 0 ? 'Nessun preferito in arrivo' : 'Ancora nessun preferito'}</p>
            <p>Tocca il cuore su un evento che ti piace: lo ritrovi qui, e il giorno prima ti mandiamo un promemoria.</p>
            <p>
              <Link to="/">Scopri gli eventi</Link>
            </p>
          </div>
        )}
        {eventi.length > 0 && (
          <ul className={`${styles.elenco} ${passati ? mieiStili.passati : ''}`}>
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
