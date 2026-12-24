import { useEffect, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useLocation } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Domande from '../Domande/Domande.jsx'
import Recensioni from '../Recensioni/Recensioni.jsx'
import { chiaveCommenti, chiaveRecensioni } from '../Recensioni/chiavi.js'
import { eventoFinito } from '../../utilita/date.js'
import { Stella } from '../Stelle/Stelle.jsx'
import styles from './RecensioniECommenti.module.css'

// Il link della scheda: /eventi/1#recensioni oppure /eventi/1#commenti (anche il vecchio #domande)
const SCHEDA_DAL_LINK = { '#recensioni': 'recensioni', '#commenti': 'commenti', '#domande': 'commenti' }

// Sotto l'evento: due schede separate, «Recensioni» (le stelle di chi c'era) e «Commenti» (commenti e domande).
// Prima dell'evento si apre su «Commenti», dopo su «Recensioni».
export default function RecensioniECommenti({ evento, mio, nomeOrganizzatore }) {
  const { utente } = useAutenticazione()
  const { hash } = useLocation()
  const sezione = useRef(null)
  const finito = eventoFinito(evento)
  const [stato, setStato] = useState({ hash, scheda: SCHEDA_DAL_LINK[hash] ?? (finito ? 'recensioni' : 'commenti') })
  // Arrivando da un avviso della campanella (…#recensioni o …#commenti) si apre la scheda giusta
  if (stato.hash !== hash) setStato({ hash, scheda: SCHEDA_DAL_LINK[hash] ?? stato.scheda })
  const scheda = stato.scheda
  const setScheda = (nuova) => setStato({ hash, scheda: nuova })

  // Stesse richieste delle schede (partono una volta sola): servono per i numeri nei titoli
  const { data: recensioni, isPending: attendoRecensioni } = useQuery({
    queryKey: chiaveRecensioni(evento.id, utente),
    queryFn: () => api.recensioni(evento.id),
  })
  const { data: commenti, isPending: attendoCommenti } = useQuery({
    queryKey: chiaveCommenti(evento.id, utente),
    queryFn: () => api.domande(evento.id),
  })

  // …e la pagina scende fin qui, quando recensioni e commenti sono arrivati (o non arriveranno). Si riprova dopo un attimo
  // perché sopra la mappa arriva dopo e spinge giù la sezione.
  const caricati = !attendoRecensioni && !attendoCommenti
  useEffect(() => {
    if (!caricati || !SCHEDA_DAL_LINK[hash]) return
    const scendi = () => sezione.current?.scrollIntoView({ block: 'start' })
    scendi()
    const attesa = setTimeout(scendi, 600)
    return () => clearTimeout(attesa)
  }, [hash, caricati])

  const schede = [
    {
      chiave: 'recensioni',
      nome: 'Recensioni',
      extra: recensioni?.riepilogo.totale > 0 && (
        <span className={styles.numero}>
          <Stella dimensione={13} />
          {recensioni.riepilogo.media.toLocaleString('it-IT', { minimumFractionDigits: 1, maximumFractionDigits: 1 })} ·{' '}
          {recensioni.riepilogo.totale}
        </span>
      ),
    },
    {
      chiave: 'commenti',
      nome: 'Commenti',
      extra: commenti?.elenco.length > 0 && <span className={styles.numero}>{commenti.elenco.length}</span>,
    },
  ]

  function tasti(e) {
    if (e.key !== 'ArrowRight' && e.key !== 'ArrowLeft') return
    const altra = scheda === 'recensioni' ? 'commenti' : 'recensioni'
    setScheda(altra)
    document.getElementById(`scheda-${altra}`)?.focus()
  }

  return (
    <section ref={sezione} id="recensioni-e-commenti" className={styles.sezione} aria-label="Recensioni e commenti">
      <div className={styles.schede} role="tablist" aria-label="Recensioni e commenti" onKeyDown={tasti}>
        {schede.map((s) => (
          <button
            key={s.chiave}
            id={`scheda-${s.chiave}`}
            type="button"
            role="tab"
            aria-selected={scheda === s.chiave}
            aria-controls={`pannello-${s.chiave}`}
            tabIndex={scheda === s.chiave ? 0 : -1}
            className={styles.scheda}
            onClick={() => setScheda(s.chiave)}
          >
            {s.nome}
            {s.extra}
          </button>
        ))}
      </div>
      <div id={`pannello-${scheda}`} role="tabpanel" aria-labelledby={`scheda-${scheda}`} className={styles.pannello}>
        {scheda === 'recensioni' ? (
          <Recensioni evento={evento} mio={mio} />
        ) : (
          <Domande evento={evento} nomeOrganizzatore={nomeOrganizzatore} />
        )}
      </div>
    </section>
  )
}
