import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from '../../api/admin.js'
import ErroreCaricamento from '../../componenti/ErroreCaricamento/ErroreCaricamento.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import { formattaDataOra } from '../../utilita/date.js'
import styles from './Admin.module.css'

// La posta dell'assistenza: a sinistra i messaggi, a destra quello aperto e la risposta.
export default function Messaggi() {
  const [aperto, setAperto] = useState(null)
  const richiesta = useQuery({ queryKey: ['admin', 'messaggi'], queryFn: api.messaggi })
  const { data, isPending } = richiesta
  const messaggio = data?.find((m) => m.id === aperto) ?? data?.[0]

  if (isPending) return <p>Carico…</p>
  if (!data) return <ErroreCaricamento query={richiesta} cosa="i messaggi" />
  if (!data.length) return <p>Nessun messaggio.</p>
  return (
    <section aria-label="Messaggi" className={styles.posta}>
      <ul className={styles.elencoPosta}>
        {data.map((m) => (
          <li key={m.id}>
            <button type="button" className={styles.mail} aria-current={m.id === messaggio.id} onClick={() => setAperto(m.id)}>
              <strong>{m.oggetto}</strong>
              <span>{m.email}</span>
              <span>
                {formattaDataOra(m.creatoIl)} · {m.rispostoIl ? 'risposto' : 'da rispondere'}
              </span>
            </button>
          </li>
        ))}
      </ul>
      {/* key: cambiando messaggio la bozza riparte vuota */}
      <Lettura key={messaggio.id} messaggio={messaggio} />
    </section>
  )
}

function Lettura({ messaggio }) {
  const queryClient = useQueryClient()
  const [testo, setTesto] = useState('')
  const rispondi = useMutation({
    mutationFn: () => api.rispondi(messaggio.id, testo),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin'] }),
  })

  return (
    <article className={styles.lettura}>
      <h2>{messaggio.oggetto}</h2>
      <p className={styles.dettaglio}>
        da {messaggio.email} · {formattaDataOra(messaggio.creatoIl)}
      </p>
      <p className={styles.corpoMail}>{messaggio.testo}</p>
      {messaggio.risposta ? (
        <>
          <h3>La tua risposta</h3>
          <p className={styles.corpoMail}>{messaggio.risposta}</p>
        </>
      ) : (
        <form
          onSubmit={(e) => {
            e.preventDefault()
            rispondi.mutate()
          }}
        >
          <textarea value={testo} onChange={(e) => setTesto(e.target.value)} rows={6} maxLength={3000} aria-label="La tua risposta" placeholder="Scrivi la risposta…" required />
          {rispondi.error && (
            <p role="alert" className={styles.errore}>
              {rispondi.error.message}
            </p>
          )}
          <Pulsante type="submit" disabled={rispondi.isPending || testo.trim() === ''}>
            {rispondi.isPending ? 'Invio…' : 'Rispondi'}
          </Pulsante>
        </form>
      )}
    </article>
  )
}
