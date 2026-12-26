import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import ErroreCaricamento from '../ErroreCaricamento/ErroreCaricamento.jsx'
import RimandaConferma from '../RimandaConferma/RimandaConferma.jsx'
import { eventoFinito } from '../../utilita/date.js'
import { useRitorno } from '../../utilita/useRitorno.js'
import styles from './Iscrizione.module.css'

const MAX_PERSONE = 10
const persone = (n) => `${n} ${n === 1 ? 'persona' : 'persone'}`

// Iscrizione all'evento dal sito: un riquadro con i posti, la scelta delle persone e, dopo, la conferma.
export default function Iscrizione({ evento }) {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const ritorno = useRitorno()
  const queryClient = useQueryClient()
  const [scelte, setScelte] = useState(null) // null = quelle già date (o 1)
  const chiave = ['iscrizione', String(evento.id), utente?.username]

  const richiesta = useQuery({ queryKey: chiave, queryFn: () => api.iscrizione(evento.id), enabled: evento.iscrizioniAperte })
  const { data } = richiesta
  const rileggi = () => queryClient.invalidateQueries({ queryKey: ['iscrizione', String(evento.id)] })
  const iscrivi = useMutation({
    mutationFn: (n) => api.iscriviti(evento.id, n),
    onSuccess: () => {
      setScelte(null)
      return rileggi()
    },
  })
  const disdici = useMutation({
    mutationFn: () => api.disdici(evento.id),
    onSuccess: () => {
      setScelte(null)
      return rileggi()
    },
  })

  // Check-in all'ingresso: chi organizza spunta chi arriva (si salva subito)
  async function spunta(username, presente) {
    queryClient.setQueryData(chiave, (d) => d && { ...d, iscritti: d.iscritti.map((i) => (i.username === username ? { ...i, presente } : i)) })
    try {
      await api.segnaPresente(evento.id, username, presente)
    } catch {
      rileggi()
    }
  }

  if (!evento.iscrizioniAperte) return null
  if (!data) return richiesta.isError ? <ErroreCaricamento query={richiesta} cosa="le iscrizioni" /> : null
  const finito = eventoFinito(evento)
  const mia = data.mia
  const numero = scelte ?? mia?.persone ?? 1
  const cambiato = mia && numero !== mia.persone
  const limitati = data.postiMassimi != null
  const restanti = limitati ? Math.max(data.postiMassimi - data.occupati, 0) : null
  const pieno = restanti === 0
  const miei = mia && !mia.inAttesa ? mia.persone : 0 // i posti che ho già
  // Chi è già dentro può salire solo se restano posti; gli altri possono aspettare, ma mai per più posti di quelli che esistono
  const massimo = limitati ? Math.min(MAX_PERSONE, miei ? miei + restanti : data.postiMassimi) : MAX_PERSONE
  const inCoda = limitati && !miei && numero > restanti // con questo numero si va in lista d'attesa: va detto prima
  const nota =
    numero < massimo || massimo === MAX_PERSONE
      ? 'Con eventuali bambini'
      : miei
        ? 'Non restano altri posti'
        : massimo === 1
          ? 'C’è un posto solo'
          : `I posti sono ${massimo} in tutto`
  const avviso =
    inCoda &&
    restanti > 0 &&
    `${restanti === 1 ? 'Resta un posto solo' : `Restano ${restanti} posti`} e tu ne chiedi ${numero}: ${mia ? 'resti' : 'vai'} in lista d’attesa. ` +
      `${restanti === 1 ? 'Con una persona sola' : `Con ${restanti} persone o meno`} ${mia ? 'entri' : 'ti iscrivi'} subito.`
  const errore = iscrivi.error ?? disdici.error
  const occupato = iscrivi.isPending || disdici.isPending
  const organizzoIo = Boolean(utente) && utente.username === evento.organizzatore.username
  const daConfermare = Boolean(utente) && !utente.emailVerificata && !mia && !organizzoIo

  function invia() {
    if (!utente) return navigate('/accedi', { state: ritorno })
    iscrivi.mutate(numero)
  }

  return (
    <section className={styles.iscrizione} aria-labelledby="titolo-iscrizione">
      <div className={styles.testa}>
        <h2 id="titolo-iscrizione">{organizzoIo ? 'Iscrizioni' : 'Iscriviti all’evento'}</h2>
        <span className={`${styles.badge} ${pieno ? styles.pieno : ''}`}>
          {!limitati ? 'Posti illimitati' : pieno ? 'Posti finiti' : restanti === 1 ? 'Ultimo posto!' : `Ancora ${restanti} posti`}
        </span>
      </div>

      {limitati && (
        <div className={styles.posti}>
          <div className={styles.binario} role="progressbar" aria-label="Posti occupati" aria-valuemin={0} aria-valuemax={data.postiMassimi} aria-valuenow={Math.min(data.occupati, data.postiMassimi)}>
            <div className={`${styles.riempimento} ${pieno ? styles.pieno : ''}`} style={{ width: `${Math.min((data.occupati / data.postiMassimi) * 100, 100)}%` }} />
          </div>
          <p>
            {data.occupati} su {data.postiMassimi} posti occupati
            {data.inAttesa > 0 && ` · ${data.inAttesa} in lista d'attesa`}
          </p>
        </div>
      )}
      {!limitati && data.occupati > 0 && <p className={styles.sottile}>{persone(data.occupati)} già {data.occupati === 1 ? 'iscritta' : 'iscritte'}</p>}

      {mia && (
        <div className={`${styles.conferma} ${mia.inAttesa ? styles.attesa : ''}`} role="status">
          <span className={styles.segno} aria-hidden="true">
            {mia.inAttesa ? '…' : '✓'}
          </span>
          <div>
            <strong>{mia.inAttesa ? `Sei in lista d'attesa (posizione ${mia.posizione})` : 'Sei iscritto'}</strong>
            <span>
              {persone(mia.persone)}
              {mia.inAttesa ? ". Se si libera un posto ti iscriviamo e ti scriviamo." : '. Ti abbiamo mandato un\'email di conferma.'}
            </span>
          </div>
        </div>
      )}

      {finito ? (
        <p className={styles.sottile}>L'evento è finito: non ci si può più iscrivere.</p>
      ) : organizzoIo ? (
        // Chi organizza non occupa un posto; se si era iscritto prima, può solo togliersi
        mia && (
          <button type="button" className={styles.disdici} disabled={occupato} onClick={() => disdici.mutate()}>
            Togli la tua iscrizione
          </button>
        )
      ) : daConfermare ? (
        <p role="status" className={styles.daConfermare}>
          Per iscriverti conferma prima la tua email: ti abbiamo scritto un link a <strong>{utente.email}</strong>.{' '}
          <RimandaConferma />
        </p>
      ) : (
        <div>
          <div className={styles.azioni}>
            <div className={styles.persone}>
              <span id="etichetta-persone">Quante persone?</span>
              <div className={styles.contatore} role="group" aria-labelledby="etichetta-persone">
                <button type="button" aria-label="Una persona in meno" disabled={numero <= 1 || occupato} onClick={() => setScelte(numero - 1)}>
                  −
                </button>
                <output aria-live="polite">{numero}</output>
                <button type="button" aria-label="Una persona in più" disabled={numero >= massimo || occupato} onClick={() => setScelte(numero + 1)}>
                  +
                </button>
              </div>
              <small>{nota}</small>
            </div>
            <div className={styles.pulsanti}>
              {(!mia || cambiato) && (
                <button type="button" className={styles.principale} disabled={occupato} onClick={invia}>
                  {mia ? 'Salva il cambiamento' : inCoda ? "Mettimi in lista d'attesa" : 'Iscriviti'}
                </button>
              )}
              {mia && (
                <button type="button" className={styles.disdici} disabled={occupato} onClick={() => disdici.mutate()}>
                  Disdici
                </button>
              )}
            </div>
          </div>
          {/* Sotto i pulsanti: comparendo non sposta niente di quello che si sta toccando */}
          <div role="status">{avviso && <p className={styles.avviso}>{avviso}</p>}</div>
        </div>
      )}
      {!mia && !finito && !daConfermare && !organizzoIo && <p className={styles.sottile}>Iscrivendoti, nome ed email del tuo account vanno a chi organizza l'evento.</p>}
      {errore && <p role="alert" className={styles.errore}>{errore.message}</p>}

      {data.iscritti && (
        <details className={styles.elenco}>
          <summary>Chi è iscritto ({data.iscritti.length})</summary>
          {data.iscritti.length === 0 ? (
            <p>Ancora nessuno.</p>
          ) : (
            <>
              <p className={styles.sottile}>
                Check-in: spunta chi arriva all’ingresso ({data.iscritti.filter((i) => i.presente).length} arrivati su{' '}
                {data.iscritti.filter((i) => !i.inAttesa).length}).
              </p>
              <ul>
                {data.iscritti.map((i) => (
                  <li key={i.username}>
                    {i.inAttesa ? (
                      <Link to={`/@${i.username}`}>{i.nome || `@${i.username}`}</Link>
                    ) : (
                      <label className={styles.checkin}>
                        <input type="checkbox" checked={i.presente} onChange={(e) => spunta(i.username, e.target.checked)} />
                        {i.nome || `@${i.username}`}
                      </label>
                    )}
                    <span>
                      {persone(i.persone)}
                      {i.inAttesa ? ' (in attesa)' : ''}
                    </span>
                  </li>
                ))}
              </ul>
            </>
          )}
          <a className={styles.scarica} href={`/api/eventi/${evento.id}/iscrizioni.csv`} download>
            Scarica l'elenco (CSV per Excel)
          </a>
        </details>
      )}
    </section>
  )
}
