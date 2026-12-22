import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Pulsante from '../Pulsante/Pulsante.jsx'
import styles from './Iscrizione.module.css'

const SEI_ORE = 6 * 60 * 60 * 1000

// Iscrizione all'evento dal sito: posti, lista d'attesa e, per chi organizza, l'elenco con il file CSV.
export default function Iscrizione({ evento }) {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [persone, setPersone] = useState(null)
  const chiave = ['iscrizione', String(evento.id), utente?.username]

  const { data } = useQuery({ queryKey: chiave, queryFn: () => api.iscrizione(evento.id), enabled: evento.iscrizioniAperte })
  const rileggi = () => queryClient.invalidateQueries({ queryKey: ['iscrizione', String(evento.id)] })
  const iscrivi = useMutation({ mutationFn: (n) => api.iscriviti(evento.id, n), onSuccess: rileggi })
  const disdici = useMutation({ mutationFn: () => api.disdici(evento.id), onSuccess: rileggi })

  if (!evento.iscrizioniAperte || !data) return null
  const termine = new Date(evento.fine ?? new Date(evento.inizio).getTime() + SEI_ORE)
  const finito = termine < new Date()
  const mia = data.mia
  const restanti = data.postiMassimi == null ? null : Math.max(data.postiMassimi - data.occupati, 0)
  const errore = iscrivi.error ?? disdici.error

  function invia(e) {
    e.preventDefault()
    if (!utente) return navigate('/accedi')
    iscrivi.mutate(persone ?? mia?.persone ?? 1)
  }

  return (
    <section className={styles.iscrizione} aria-label="Iscrizione">
      <h2>Iscrizione</h2>
      <p className={styles.posti}>
        {restanti === null ? (
          <>
            <strong>{data.occupati}</strong> {data.occupati === 1 ? 'persona iscritta' : 'persone iscritte'} · posti illimitati
          </>
        ) : restanti > 0 ? (
          <>
            <strong>{restanti}</strong> {restanti === 1 ? 'posto libero' : 'posti liberi'} su {data.postiMassimi}
          </>
        ) : (
          <>
            <strong>Posti finiti</strong> ({data.postiMassimi}){data.inAttesa > 0 && ` · ${data.inAttesa} in lista d'attesa`}
          </>
        )}
      </p>

      {mia && (
        <p className={styles.stato} role="status">
          {mia.inAttesa
            ? `Sei in lista d'attesa (posizione ${mia.posizione}) per ${mia.persone} ${mia.persone === 1 ? 'persona' : 'persone'}. Ti scriviamo se si libera un posto.`
            : `Sei iscritto per ${mia.persone} ${mia.persone === 1 ? 'persona' : 'persone'}.`}
        </p>
      )}

      {!finito && (
        <form onSubmit={invia} className={styles.modulo}>
          <label>
            Persone (con eventuali bambini)
            <select value={persone ?? mia?.persone ?? 1} onChange={(e) => setPersone(Number(e.target.value))}>
              {Array.from({ length: 10 }, (_, i) => i + 1).map((n) => (
                <option key={n} value={n}>
                  {n}
                </option>
              ))}
            </select>
          </label>
          <Pulsante type="submit" disabled={iscrivi.isPending}>
            {mia ? 'Aggiorna' : restanti === 0 ? "Mettimi in lista d'attesa" : 'Iscriviti'}
          </Pulsante>
          {mia && (
            <Pulsante type="button" variante="secondario" disabled={disdici.isPending} onClick={() => disdici.mutate()}>
              Disdici
            </Pulsante>
          )}
        </form>
      )}
      {!finito && !mia && <p className={styles.nota}>Iscrivendoti, nome ed email del tuo account vanno a chi organizza.</p>}
      {finito && <p className={styles.nota}>L'evento è finito.</p>}
      {errore && <p role="alert">{errore.message}</p>}

      {data.iscritti && (
        <details className={styles.elenco}>
          <summary>Chi è iscritto ({data.iscritti.length})</summary>
          {data.iscritti.length === 0 ? (
            <p>Ancora nessuno.</p>
          ) : (
            <ul>
              {data.iscritti.map((i) => (
                <li key={i.username}>
                  <Link to={`/@${i.username}`}>{i.nome || `@${i.username}`}</Link>
                  <span>
                    {i.persone} {i.inAttesa ? '· in attesa' : ''}
                  </span>
                </li>
              ))}
            </ul>
          )}
          <a className={styles.scarica} href={`/api/eventi/${evento.id}/iscrizioni.csv`} download>
            Scarica l'elenco (CSV per Excel)
          </a>
        </details>
      )}
    </section>
  )
}
