import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { inputDaIso, isoDaInput } from '../../utilita/date.js'

const MAX_CATEGORIE = 3

const vuoto = {
  titolo: '',
  descrizione: '',
  inizio: '',
  fine: '',
  luogo: '',
  indirizzo: '',
  latitudine: '',
  longitudine: '',
  prezzo: '0',
  linkEsterno: '',
  categorie: [],
}

// Pubblica un evento nuovo (/eventi/nuovo) oppure modifica uno esistente (/eventi/:id/modifica).
export default function ModuloEvento() {
  const { id } = useParams()
  const modifica = id !== undefined
  const { utente } = useAutenticazione()

  const { data: esistente, isPending, error } = useQuery({
    queryKey: ['evento', id],
    queryFn: () => api.dettaglioEvento(id),
    enabled: modifica,
  })

  if (modifica && isPending) return <main className={styles.pagina}>Carico l’evento…</main>
  if (modifica && (error || esistente.organizzatore.username !== utente.username)) {
    return (
      <main className={styles.pagina}>
        <h1>Non puoi modificare questo evento</h1>
        <p>Non esiste, oppure non è tuo.</p>
        <Link to="/">← Torna agli eventi</Link>
      </main>
    )
  }

  // Il modulo vero e proprio parte già riempito (key: ricomincia da capo se cambia l'evento)
  return <FormEvento key={id ?? 'nuovo'} id={id} iniziale={esistente ? daEvento(esistente) : vuoto} utente={utente} />
}

function daEvento(evento) {
  return {
    titolo: evento.titolo,
    descrizione: evento.descrizione ?? '',
    inizio: inputDaIso(evento.inizio),
    fine: inputDaIso(evento.fine),
    luogo: evento.luogo,
    indirizzo: evento.indirizzo,
    latitudine: String(evento.latitudine),
    longitudine: String(evento.longitudine),
    prezzo: String(evento.prezzo),
    linkEsterno: evento.linkEsterno ?? '',
    categorie: evento.categorie.map((c) => c.id),
  }
}

function FormEvento({ id, iniziale, utente }) {
  const modifica = id !== undefined
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [dati, setDati] = useState(iniziale)
  const [errore, setErrore] = useState(null) // { campo, messaggio }
  const [posizione, setPosizione] = useState('')

  const { data: categorie } = useQuery({ queryKey: ['categorie'], queryFn: api.categorie, staleTime: 5 * 60_000 })

  const invio = useMutation({
    mutationFn: (corpo) => (modifica ? api.modificaEvento(id, corpo) : api.creaEvento(corpo)),
    onSuccess: (evento) => {
      queryClient.setQueryData(['evento', String(evento.id)], evento)
      queryClient.invalidateQueries({ queryKey: ['eventi'] })
      queryClient.invalidateQueries({ queryKey: ['mieiEventi'] })
      navigate(`/eventi/${evento.id}`, { replace: true })
    },
    onError: (e) => setErrore({ campo: e.campo, messaggio: e.message }),
  })

  const cambia = (campo) => (valore) => setDati((d) => ({ ...d, [campo]: valore }))
  const erroreDi = (campo) => (errore?.campo === campo ? errore.messaggio : undefined)

  function alternaCategoria(idCategoria) {
    setDati((d) => ({
      ...d,
      categorie: d.categorie.includes(idCategoria)
        ? d.categorie.filter((c) => c !== idCategoria)
        : [...d.categorie, idCategoria],
    }))
  }

  function usaLaMiaPosizione() {
    if (!navigator.geolocation) {
      setPosizione('Il tuo browser non sa dirci dove sei.')
      return
    }
    setPosizione('Cerco la tua posizione…')
    navigator.geolocation.getCurrentPosition(
      (p) => {
        setDati((d) => ({ ...d, latitudine: p.coords.latitude.toFixed(6), longitudine: p.coords.longitude.toFixed(6) }))
        setPosizione('Posizione impostata.')
      },
      () => setPosizione('Non riesco a leggere la posizione: scrivila a mano.'),
    )
  }

  function invia(evento) {
    evento.preventDefault()
    setErrore(null)
    if (dati.categorie.length === 0) {
      setErrore({ campo: 'categorie', messaggio: 'Scegli almeno una categoria' })
      return
    }
    invio.mutate({
      titolo: dati.titolo,
      descrizione: dati.descrizione,
      inizio: isoDaInput(dati.inizio),
      fine: isoDaInput(dati.fine),
      luogo: dati.luogo,
      indirizzo: dati.indirizzo,
      latitudine: dati.latitudine === '' ? null : Number(dati.latitudine),
      longitudine: dati.longitudine === '' ? null : Number(dati.longitudine),
      prezzo: dati.prezzo === '' ? null : Number(dati.prezzo),
      linkEsterno: dati.linkEsterno,
      categorie: dati.categorie,
    })
  }

  const erroreGenerale = errore && !errore.campo ? errore.messaggio : null
  // Errori su campi che non hanno una casella propria (es. un codice senza campo) li mostriamo in alto
  const campiConCasella = ['titolo', 'descrizione', 'inizio', 'fine', 'luogo', 'indirizzo', 'latitudine', 'longitudine', 'prezzo', 'linkEsterno', 'categorie']
  const erroreAltrove = errore?.campo && !campiConCasella.includes(errore.campo) ? errore.messaggio : null

  return (
    <main className={styles.pagina}>
      <h1>{modifica ? 'Modifica evento' : 'Pubblica un evento'}</h1>
      {!utente.emailVerificata && (
        <p role="alert" className={styles.erroreGenerale}>
          Per pubblicare devi prima confermare la tua email: apri il link che ti abbiamo scritto.
        </p>
      )}
      <form onSubmit={invia} className={styles.modulo} noValidate>
        {(erroreGenerale || erroreAltrove) && (
          <p role="alert" className={styles.erroreGenerale}>
            {erroreGenerale || erroreAltrove}
          </p>
        )}
        <Campo etichetta="Titolo" valore={dati.titolo} onChange={cambia('titolo')} errore={erroreDi('titolo')} maxLength={100} required />
        <Campo
          etichetta="Descrizione (facoltativa)"
          tipo="textarea"
          valore={dati.descrizione}
          onChange={cambia('descrizione')}
          errore={erroreDi('descrizione')}
          maxLength={2000}
        />
        <Campo etichetta="Inizio" tipo="datetime-local" valore={dati.inizio} onChange={cambia('inizio')} errore={erroreDi('inizio')} required />
        <Campo
          etichetta="Fine (facoltativa)"
          tipo="datetime-local"
          valore={dati.fine}
          onChange={cambia('fine')}
          errore={erroreDi('fine')}
          min={dati.inizio || undefined}
        />
        <Campo etichetta="Nome del luogo" valore={dati.luogo} onChange={cambia('luogo')} errore={erroreDi('luogo')} maxLength={100} aiuto="Es. Pub Da Mario" required />
        <Campo etichetta="Indirizzo" valore={dati.indirizzo} onChange={cambia('indirizzo')} errore={erroreDi('indirizzo')} maxLength={200} aiuto="Es. Via Roma 12, Milano" required />
        <Campo
          etichetta="Latitudine"
          tipo="number"
          step="any"
          valore={dati.latitudine}
          onChange={cambia('latitudine')}
          errore={erroreDi('latitudine')}
          aiuto="Per ora la posizione si scrive a mano o si prende da qui sotto: la puntina sulla mappa arriva presto."
          required
        />
        <Campo etichetta="Longitudine" tipo="number" step="any" valore={dati.longitudine} onChange={cambia('longitudine')} errore={erroreDi('longitudine')} required />
        <p className={styles.link}>
          <Pulsante type="button" variante="secondario" onClick={usaLaMiaPosizione}>
            Usa la mia posizione
          </Pulsante>
          {posizione && <span role="status"> {posizione}</span>}
        </p>
        <Campo etichetta="Prezzo in € (0 se è gratis)" tipo="number" step="0.01" min="0" valore={dati.prezzo} onChange={cambia('prezzo')} errore={erroreDi('prezzo')} required />
        <Campo etichetta="Link (facoltativo)" tipo="url" valore={dati.linkEsterno} onChange={cambia('linkEsterno')} errore={erroreDi('linkEsterno')} maxLength={500} aiuto="Es. https://… per biglietti o informazioni" />
        <fieldset>
          <legend>Categorie (da 1 a {MAX_CATEGORIE})</legend>
          {(categorie ?? []).map((c) => {
            const scelta = dati.categorie.includes(c.id)
            const casellaDisattivata = !scelta && dati.categorie.length >= MAX_CATEGORIE
            return (
              <label key={c.id} style={{ display: 'inline-flex', gap: 6, marginRight: 16, minHeight: 36, alignItems: 'center' }}>
                <input type="checkbox" checked={scelta} disabled={casellaDisattivata} onChange={() => alternaCategoria(c.id)} />
                {c.nome}
              </label>
            )
          })}
          {erroreDi('categorie') && (
            <p role="alert" className={styles.erroreGenerale}>
              {erroreDi('categorie')}
            </p>
          )}
        </fieldset>
        <p />
        <Pulsante type="submit" disabled={invio.isPending}>
          {invio.isPending ? 'Salvo…' : modifica ? 'Salva le modifiche' : 'Pubblica'}
        </Pulsante>
      </form>
      <p className={styles.link}>
        <Link to={modifica ? `/eventi/${id}` : '/'}>Annulla</Link>
      </p>
    </main>
  )
}
