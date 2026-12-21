import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/admin.js'
import styles from './Admin.module.css'

const NUMERI = [
  ['segnalazioniAperte', 'Segnalazioni da vedere', 'segnalazioni'],
  ['messaggiDaLeggere', 'Messaggi senza risposta', 'messaggi'],
  ['eventiInProgramma', 'Eventi in programma', 'eventi'],
  ['utenti', 'Utenti registrati', 'utenti'],
  ['visite', 'Visite agli eventi'],
  ['cuori', 'Cuori messi'],
]

// I numeri del sito a colpo d'occhio; quelli con una sezione si cliccano.
export default function Riepilogo({ vai }) {
  const { data, isPending, isError } = useQuery({ queryKey: ['admin', 'riepilogo'], queryFn: api.riepilogo })
  if (isPending) return <p>Carico…</p>
  if (isError) return <p role="alert">Non riesco a caricare i numeri.</p>
  return (
    <ul className={styles.numeri}>
      {NUMERI.map(([chiave, nome, sezione]) => {
        const contenuto = (
          <>
            <strong>{data[chiave].toLocaleString('it-IT')}</strong>
            <span>{nome}</span>
          </>
        )
        return (
          <li key={chiave}>
            {sezione ? (
              <button type="button" className={styles.numero} onClick={() => vai(sezione)}>
                {contenuto}
              </button>
            ) : (
              <div className={styles.numero}>{contenuto}</div>
            )}
          </li>
        )
      })}
    </ul>
  )
}
