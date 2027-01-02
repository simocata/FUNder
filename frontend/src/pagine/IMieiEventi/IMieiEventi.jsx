import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/dashboard.js'
import { cancellaEvento } from '../../api/eventi.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import Grafico from '../Admin/Grafico.jsx'
import Variazione from '../Admin/Variazione.jsx'
import pannello from '../Admin/Panoramica.module.css'
import { formattaDataOra } from '../../utilita/date.js'
import styles from './IMieiEventi.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'
import home from '../Home/Home.module.css'

const MISURE = [
  ['visite', 'Visite'],
  ['cuori', 'Cuori'],
  ['vanno', 'Ci vado'],
]
const FILTRI = [
  ['tutti', 'Tutti'],
  ['programma', 'In programma'],
  ['finiti', 'Finiti'],
]

// Dove chi pubblica gestisce i propri eventi; in alto, un colpo d'occhio sui numeri.
export default function IMieiEventi() {
  useTitolo('I miei eventi')
  const queryClient = useQueryClient()
  const [giorni, setGiorni] = useState(30)
  const [misura, setMisura] = useState('visite')
  const [filtro, setFiltro] = useState('programma')
  const richiesta = useQuery({
    queryKey: ['dashboard', giorni],
    queryFn: () => api.dashboard(giorni),
    placeholderData: keepPreviousData,
  })
  const { data, isPending, isError } = richiesta
  const cancella = useMutation({
    mutationFn: cancellaEvento,
    onSuccess: () => queryClient.invalidateQueries(),
  })

  if (isPending) return <main className={styles.pagina}>Carico i tuoi eventi…</main>
  if (isError && !data) {
    return (
      <main className={styles.pagina}>
        <ErroreCaricamento query={richiesta} cosa="i tuoi eventi" />
      </main>
    )
  }

  const totale = (chiave) => data.serie.reduce((somma, g) => somma + g[chiave], 0)
  const nomeMisura = MISURE.find(([chiave]) => chiave === misura)[1]
  const visibili = data.eventi.filter((e) => filtro === 'tutti' || (filtro === 'finiti') === e.finito)

  function conferma(evento) {
    const recensioni = evento.finito ? ' Le recensioni, se ce ne sono, restano sul tuo profilo.' : ''
    if (window.confirm(`Cancellare «${evento.titolo}»? Non si può annullare.${recensioni}`)) cancella.mutate(evento.id)
  }

  return (
    <main className={styles.pagina}>
      <div className={styles.testa}>
        <h1>I miei eventi</h1>
        <Link to="/eventi/nuovo" className={styles.pubblica}>
          Pubblica un evento
        </Link>
      </div>

      {data.eventi.length === 0 ? (
        <p>Non hai ancora pubblicato nessun evento. Quando lo farai, qui li gestisci e vedi come vanno.</p>
      ) : (
        <>
          <div className={styles.riepilogo}>
            <div className={pannello.periodo} role="group" aria-label="Periodo">
              {[7, 30, 90].map((n) => (
                <button key={n} type="button" className={pannello.giorni} aria-pressed={giorni === n} onClick={() => setGiorni(n)}>
                  {n} giorni
                </button>
              ))}
            </div>
            <div className={styles.numeri}>
              {MISURE.map(([chiave, nome]) => (
                <button key={chiave} type="button" className={styles.numero} aria-pressed={misura === chiave} onClick={() => setMisura(chiave)}>
                  <span>{nome}</span>
                  <strong>{totale(chiave).toLocaleString('it-IT')}</strong>
                  <Variazione adesso={totale(chiave)} prima={data.precedente[chiave]} />
                </button>
              ))}
            </div>
          </div>
          <details className={styles.andamento}>
            <summary>Vedi l'andamento di «{nomeMisura}» negli ultimi {giorni} giorni</summary>
            <Grafico key={`${misura}-${giorni}`} nome={nomeMisura} punti={data.serie.map((g) => ({ giorno: g.giorno, valore: g[misura] }))} />
          </details>

          <div className={styles.filtri} role="group" aria-label="Quali eventi">
            {FILTRI.map(([chiave, nome]) => (
              <button key={chiave} type="button" className={styles.filtro} aria-pressed={filtro === chiave} onClick={() => setFiltro(chiave)}>
                {nome}
              </button>
            ))}
          </div>

          {visibili.length === 0 && (
            <div className={home.vuoto}>
              {data.eventi.length === 0 ? (
                <>
                  <p className={home.vuotoTitolo}>Non hai ancora pubblicato eventi</p>
                  <p>Bastano pochi minuti: titolo, data, luogo e una foto. Chi ti segue riceverà un avviso.</p>
                  <p>
                    <Link to="/eventi/nuovo">Pubblica il tuo primo evento</Link>
                  </p>
                </>
              ) : (
                <p>Nessun evento in questa lista.</p>
              )}
            </div>
          )}
          <ul className={styles.elenco}>
            {visibili.map((e) => (
              <li key={e.id} className={styles.evento}>
                <div className={styles.titolo}>
                  <Link to={`/eventi/${e.id}`}>{e.titolo}</Link>
                  <span className={styles.quando}>{formattaDataOra(e.inizio)}</span>
                  <span className={styles.etichette}>
                    {e.finito && <span>Finito</span>}
                    {!e.visibile && <span className={styles.nascosto}>Nascosto</span>}
                    {e.iscrizioniAperte && <span>Iscrizione</span>}
                    {e.chiediPartecipazione && <span>Sondaggio</span>}
                  </span>
                </div>
                <dl className={styles.dati}>
                  <div>
                    <dt>Visite ({giorni} gg)</dt>
                    <dd>{e.visiteNelPeriodo}</dd>
                  </div>
                  <div>
                    <dt>Cuori</dt>
                    <dd>{e.cuori}</dd>
                  </div>
                  {e.iscrizioniAperte && (
                    <>
                      <div>
                        <dt>Iscritti</dt>
                        <dd>
                          {e.iscritti}
                          {e.postiMassimi != null && ` / ${e.postiMassimi}`}
                        </dd>
                      </div>
                      <div>
                        <dt>In attesa</dt>
                        <dd>{e.inAttesa}</dd>
                      </div>
                    </>
                  )}
                  {e.chiediPartecipazione && (
                    <>
                      <div>
                        <dt>Ci vado</dt>
                        <dd>{e.vanno}</dd>
                      </div>
                      <div>
                        <dt>Forse</dt>
                        <dd>{e.forse}</dd>
                      </div>
                    </>
                  )}
                </dl>
                <div className={styles.azioni}>
                  <Link to={`/eventi/${e.id}`}>Apri</Link>
                  <Link to={`/eventi/${e.id}/modifica`}>Modifica</Link>
                  <Link to={`/eventi/nuovo?copiaDa=${e.id}`}>Duplica</Link>
                  {e.iscrizioniAperte && (
                    <a href={`/api/eventi/${e.id}/iscrizioni.csv`} download>
                      Scarica iscritti (CSV)
                    </a>
                  )}
                  <button type="button" className={styles.cancella} onClick={() => conferma(e)} disabled={cancella.isPending}>
                    Cancella
                  </button>
                </div>
                {cancella.isError && cancella.variables === e.id && (
                  <p role="alert" className={styles.errore}>
                    {cancella.error.message}
                  </p>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </main>
  )
}
