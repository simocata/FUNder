import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/admin.js'
import Grafico from './Grafico.jsx'
import styles from './Panoramica.module.css'

const MISURE = [
  ['visite', 'Visite'],
  ['utenti', 'Nuovi utenti'],
  ['eventi', 'Nuovi eventi'],
  ['cuori', 'Cuori'],
]

// La differenza con il periodo prima: freccia, segno e percentuale (non solo il colore)
function Variazione({ adesso, prima }) {
  if (prima === 0) return <span className={styles.neutra}>{adesso === 0 ? 'nessuno anche prima' : 'prima zero'}</span>
  const percento = Math.round(((adesso - prima) / prima) * 100)
  if (percento === 0) return <span className={styles.neutra}>stabile</span>
  return (
    <span className={percento > 0 ? styles.su : styles.giu}>
      {percento > 0 ? '▲ +' : '▼ '}
      {percento}%
    </span>
  )
}

// "Come sta andando il sito": numeri del periodo, andamento, classifiche e cose da fare.
export default function Panoramica({ vai }) {
  const [giorni, setGiorni] = useState(30)
  const [misura, setMisura] = useState('visite')
  const { data: riepilogo } = useQuery({ queryKey: ['admin', 'riepilogo'], queryFn: api.riepilogo })
  const { data, isPending, isError } = useQuery({
    queryKey: ['admin', 'statistiche', giorni],
    queryFn: () => api.statistiche(giorni),
    placeholderData: keepPreviousData,
  })

  if (isPending) return <p>Carico…</p>
  if (isError) return <p role="alert">Non riesco a caricare le statistiche.</p>

  const totale = (chiave) => data.serie.reduce((somma, g) => somma + g[chiave], 0)
  const nomeMisura = MISURE.find(([chiave]) => chiave === misura)[1]
  const massimoCategorie = Math.max(...data.categorie.map((c) => c.visite), 1)

  return (
    <div className={styles.panoramica}>
      <div className={styles.periodo} role="group" aria-label="Periodo">
        {[7, 30, 90].map((n) => (
          <button key={n} type="button" className={styles.giorni} aria-pressed={giorni === n} onClick={() => setGiorni(n)}>
            {n} giorni
          </button>
        ))}
      </div>

      {riepilogo && (riepilogo.segnalazioniAperte > 0 || riepilogo.messaggiDaLeggere > 0) && (
        <div className={styles.daFare}>
          <strong>Da fare</strong>
          {riepilogo.segnalazioniAperte > 0 && (
            <button type="button" onClick={() => vai('segnalazioni')}>
              Segnalazioni da vedere: {riepilogo.segnalazioniAperte}
            </button>
          )}
          {riepilogo.messaggiDaLeggere > 0 && (
            <button type="button" onClick={() => vai('messaggi')}>
              Messaggi senza risposta: {riepilogo.messaggiDaLeggere}
            </button>
          )}
        </div>
      )}

      <div className={styles.carte}>
        {MISURE.map(([chiave, nome]) => (
          <button key={chiave} type="button" className={styles.carta} aria-pressed={misura === chiave} onClick={() => setMisura(chiave)}>
            <span>{nome}</span>
            <strong>{totale(chiave).toLocaleString('it-IT')}</strong>
            <Variazione adesso={totale(chiave)} prima={data.precedente[chiave]} />
          </button>
        ))}
      </div>
      <p className={styles.nota}>
        Ultimi {giorni} giorni, confrontati con i {giorni} prima.
        {riepilogo && ` In tutto: ${riepilogo.utenti} utenti e ${riepilogo.eventiInProgramma} eventi in programma.`}
      </p>

      <section className={styles.riquadro}>
        <h2>{nomeMisura}</h2>
        <Grafico key={`${misura}-${giorni}`} nome={nomeMisura} punti={data.serie.map((g) => ({ giorno: g.giorno, valore: g[misura] }))} />
      </section>

      <div className={styles.coppia}>
        <section className={styles.riquadro}>
          <h2>Eventi più visti</h2>
          {data.eventiPiuVisti.length === 0 && <p>Ancora nessuna visita.</p>}
          <ol className={styles.classifica}>
            {data.eventiPiuVisti.map((e) => (
              <li key={e.id}>
                <Link to={`/eventi/${e.id}`}>{e.titolo}</Link>
                <span>{e.visite.toLocaleString('it-IT')}</span>
              </li>
            ))}
          </ol>
        </section>
        <section className={styles.riquadro}>
          <h2>Categorie più viste</h2>
          {data.categorie.length === 0 && <p>Ancora nessuna visita.</p>}
          <ul className={styles.barre}>
            {data.categorie.map((c) => (
              <li key={c.nome}>
                <span>{c.nome}</span>
                <span>{c.visite.toLocaleString('it-IT')}</span>
                <div style={{ width: `${(c.visite / massimoCategorie) * 100}%` }} />
              </li>
            ))}
          </ul>
        </section>
      </div>
    </div>
  )
}
