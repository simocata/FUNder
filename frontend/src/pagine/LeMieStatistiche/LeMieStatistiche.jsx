import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/dashboard.js'
import Grafico from '../Admin/Grafico.jsx'
import Variazione from '../Admin/Variazione.jsx'
import pannello from '../Admin/Panoramica.module.css'
import { formattaDataOra } from '../../utilita/date.js'
import styles from './LeMieStatistiche.module.css'

const MISURE = [
  ['visite', 'Visite'],
  ['cuori', 'Cuori'],
  ['vanno', 'Ci vado'],
]

// Per chi pubblica: come stanno andando i propri eventi (visite, cuori, chi viene).
export default function LeMieStatistiche() {
  const [giorni, setGiorni] = useState(30)
  const [misura, setMisura] = useState('visite')
  const { data, isPending, isError } = useQuery({
    queryKey: ['dashboard', giorni],
    queryFn: () => api.dashboard(giorni),
    placeholderData: keepPreviousData,
  })

  if (isPending) return <main className={styles.pagina}>Carico…</main>
  if (isError) return <main className={styles.pagina}><p role="alert">Non riesco a caricare le statistiche.</p></main>

  if (data.eventi.length === 0) {
    return (
      <main className={styles.pagina}>
        <h1>Le mie statistiche</h1>
        <p>Non hai ancora pubblicato eventi. Quando lo farai, qui vedrai visite, cuori e chi ci va.</p>
        <Link to="/eventi/nuovo">Pubblica un evento</Link>
      </main>
    )
  }

  const totale = (chiave) => data.serie.reduce((somma, g) => somma + g[chiave], 0)
  const nomeMisura = MISURE.find(([chiave]) => chiave === misura)[1]

  return (
    <main className={styles.pagina}>
      <div className={styles.testa}>
        <h1>Le mie statistiche</h1>
        <div className={pannello.periodo} role="group" aria-label="Periodo">
          {[7, 30, 90].map((n) => (
            <button key={n} type="button" className={pannello.giorni} aria-pressed={giorni === n} onClick={() => setGiorni(n)}>
              {n} giorni
            </button>
          ))}
        </div>
      </div>

      <div className={pannello.carte}>
        {MISURE.map(([chiave, nome]) => (
          <button key={chiave} type="button" className={pannello.carta} aria-pressed={misura === chiave} onClick={() => setMisura(chiave)}>
            <span>{nome}</span>
            <strong>{totale(chiave).toLocaleString('it-IT')}</strong>
            <Variazione adesso={totale(chiave)} prima={data.precedente[chiave]} />
          </button>
        ))}
      </div>
      <p className={pannello.nota}>
        Ultimi {giorni} giorni, confrontati con i {giorni} prima. «Ci vado» conta le persone che hanno risposto in quei giorni.
      </p>

      <section className={pannello.riquadro}>
        <h2>{nomeMisura}</h2>
        <Grafico key={`${misura}-${giorni}`} nome={nomeMisura} punti={data.serie.map((g) => ({ giorno: g.giorno, valore: g[misura] }))} />
      </section>

      <section className={pannello.riquadro}>
        <h2>I miei eventi</h2>
        <div className={styles.scorri}>
          <table className={styles.tabella}>
            <thead>
              <tr>
                <th scope="col">Evento</th>
                <th scope="col">Visite ({giorni} gg)</th>
                <th scope="col">Visite in tutto</th>
                <th scope="col">Cuori</th>
                <th scope="col">Ci vado</th>
                <th scope="col">Forse</th>
                <th scope="col">Non posso</th>
              </tr>
            </thead>
            <tbody>
              {data.eventi.map((e) => (
                <tr key={e.id}>
                  <th scope="row">
                    <Link to={`/eventi/${e.id}`}>{e.titolo}</Link>
                    <span className={styles.stato}>
                      {formattaDataOra(e.inizio)}
                      {e.finito ? ' · finito' : ''}
                      {!e.visibile ? ' · nascosto' : ''}
                    </span>
                  </th>
                  <td>{e.visiteNelPeriodo}</td>
                  <td>{e.visite}</td>
                  <td>{e.cuori}</td>
                  <td>{e.chiediPartecipazione ? e.vanno : '–'}</td>
                  <td>{e.chiediPartecipazione ? e.forse : '–'}</td>
                  <td>{e.chiediPartecipazione ? e.non : '–'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className={pannello.nota}>Il trattino significa che per quell'evento non hai attivato «Chiedi chi viene».</p>
      </section>
    </main>
  )
}
