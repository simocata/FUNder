import { lazy, Suspense, useEffect, useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/auth.js'
import * as apiEventi from '../../api/eventi.js'
import { cercaLuogo, cittaDi } from '../../api/geocodifica.js'
import * as apiProfili from '../../api/profili.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import Vetrina from '../../componenti/Vetrina/Vetrina.jsx'
import { intervalloDate, intervalloQuando } from '../../utilita/date.js'
import styles from './Home.module.css'

// La mappa con tutte le puntine (e Leaflet) si scarica solo quando si sceglie la vista a mappa
const MappaEventi = lazy(() => import('../../componenti/MappaEventi/MappaEventi.jsx'))

// La home: filtri + elenco degli eventi in programma.
export default function Home() {
  const { utente } = useAutenticazione()
  const [reinvio, setReinvio] = useState({ stato: 'fermo', messaggio: '' }) // fermo | invio | ok | errore
  const [categorieScelte, setCategorieScelte] = useState([])
  const [prezzo, setPrezzo] = useState('tutti') // tutti | gratis | 10 | 20
  const [quando, setQuando] = useState('sempre') // sempre | stasera | weekend
  const [pagina, setPagina] = useState(0)
  const [parola, setParola] = useState('') // quello che si sta scrivendo
  const [parolaCercata, setParolaCercata] = useState('') // quello che si cerca davvero (dopo una piccola pausa)
  const [dalGiorno, setDalGiorno] = useState('')
  const [alGiorno, setAlGiorno] = useState('')
  const [vista, setVista] = useState('elenco') // elenco | mappa
  // "Vicino a me": la posizione di chi cerca resta solo qui nel browser, il backend non la salva
  const [vicino, setVicino] = useState(null) // { lat, lng, etichetta }
  const [raggio, setRaggio] = useState('25')
  const [citta, setCitta] = useState('')
  const [messaggioPosizione, setMessaggioPosizione] = useState('')
  const [cercandoCitta, setCercandoCitta] = useState(false)

  // Si cerca quando chi scrive fa una piccola pausa, non a ogni lettera
  useEffect(() => {
    const attesa = setTimeout(() => {
      setParolaCercata(parola.trim())
      setPagina(0)
    }, 400)
    return () => clearTimeout(attesa)
  }, [parola])

  const periodo = quando === 'date' ? intervalloDate(dalGiorno, alGiorno) : intervalloQuando(quando)
  const filtriBase = {
    categorie: categorieScelte,
    prezzoMax: prezzo === 'tutti' ? undefined : prezzo === 'gratis' ? 0 : Number(prezzo),
    ...periodo,
    q: parolaCercata,
    ...(vicino ? { lat: vicino.lat, lng: vicino.lng, raggioKm: Number(raggio) } : {}),
  }
  const chiaveFiltri = { categorieScelte, prezzo, quando, dalGiorno, alGiorno, parolaCercata, lat: vicino?.lat, lng: vicino?.lng, raggio }

  const { data: punti, isPending: caricoMappa, isError: erroreMappa } = useQuery({
    queryKey: ['eventi', 'mappa', chiaveFiltri],
    queryFn: () => apiEventi.eventiPerMappa(filtriBase),
    enabled: vista === 'mappa',
    placeholderData: keepPreviousData,
  })

  const { data: categorie } = useQuery({ queryKey: ['categorie'], queryFn: apiEventi.categorie, staleTime: 5 * 60_000 })

  const { data, isPending, isError, isFetching, refetch } = useQuery({
    queryKey: ['eventi', { ...chiaveFiltri, pagina }],
    queryFn: () => apiEventi.cercaEventi({ ...filtriBase, pagina }),
    enabled: vista === 'elenco',
    placeholderData: keepPreviousData,
  })

  async function rimandaEmail() {
    setReinvio({ stato: 'invio', messaggio: '' })
    try {
      await api.reinviaVerifica()
      setReinvio({ stato: 'ok', messaggio: 'Fatto: ti abbiamo scritto un nuovo link.' })
    } catch (e) {
      setReinvio({ stato: 'errore', messaggio: e.message || 'Non riusciamo a inviarla ora, riprova più tardi.' })
    }
  }

  // Ogni volta che cambia un filtro si riparte dalla prima pagina
  const cambia = (imposta) => (valore) => {
    imposta(valore)
    setPagina(0)
  }

  function usaLaMiaPosizione() {
    if (!navigator.geolocation) {
      setMessaggioPosizione('Il tuo browser non sa dirci dove sei: scrivi una città.')
      return
    }
    setMessaggioPosizione('Cerco la tua posizione…')
    navigator.geolocation.getCurrentPosition(
      (p) => {
        const { latitude: lat, longitude: lng } = p.coords
        cambia(setVicino)({ lat, lng, etichetta: 'la tua posizione' })
        setMessaggioPosizione('')
        // Appena si sa il nome della città prende il posto di "la tua posizione"; se non si sa, pazienza
        cittaDi(lat, lng)
          .then(({ nome }) => setVicino((v) => (v?.lat === lat && v?.lng === lng ? { ...v, etichetta: nome } : v)))
          .catch(() => {})
      },
      () => setMessaggioPosizione('Non riesco a leggere la tua posizione: scrivi una città qui sotto.'),
    )
  }

  async function cercaCitta(evento) {
    evento.preventDefault()
    if (citta.trim().length < 3) return
    setCercandoCitta(true)
    setMessaggioPosizione('')
    try {
      const trovata = await cercaLuogo(citta.trim())
      cambia(setVicino)({ lat: trovata.latitudine, lng: trovata.longitudine, etichetta: citta.trim() })
    } catch (e) {
      setMessaggioPosizione(e.message)
    } finally {
      setCercandoCitta(false)
    }
  }

  function alternaCategoria(slug) {
    cambia(setCategorieScelte)(
      categorieScelte.includes(slug) ? categorieScelte.filter((c) => c !== slug) : [...categorieScelte, slug],
    )
  }

  // "Dai profili che segui": solo per chi è loggato, e solo se c'è qualcosa da mostrare
  const { data: seguiti } = useQuery({
    queryKey: ['eventi', 'seguiti'],
    queryFn: () => apiProfili.eventiSeguiti(0),
    enabled: Boolean(utente),
  })

  const eventi = data?.contenuto ?? []

  return (
    <main>
      <Vetrina>
        <div className={styles.vicino}>
          {vicino ? (
            <p>
              Eventi entro{' '}
              <select
                aria-label="Raggio di ricerca"
                value={raggio}
                onChange={(e) => cambia(setRaggio)(e.target.value)}
              >
                {['5', '10', '25', '50', '100'].map((km) => (
                  <option key={km} value={km}>
                    {km} km
                  </option>
                ))}
              </select>{' '}
              da <strong>{vicino.etichetta}</strong>{' '}
              <button type="button" onClick={() => cambia(setVicino)(null)}>
                Togli
              </button>
            </p>
          ) : (
            <form onSubmit={cercaCitta} className={styles.cittaForm}>
              <Pulsante type="button" variante="secondario" onClick={usaLaMiaPosizione}>
                Vicino a me
              </Pulsante>
              <div className={styles.barra}>
                <label>
                  <span className={styles.nascostoAgliOcchi}>Città</span>
                  <input
                    type="text"
                    value={citta}
                    onChange={(e) => setCitta(e.target.value)}
                    placeholder="Oppure scrivi una città"
                    enterKeyHint="search"
                    maxLength={100}
                  />
                </label>
                <button
                  type="submit"
                  className={styles.lente}
                  aria-label={cercandoCitta ? 'Cerco…' : 'Cerca'}
                  aria-busy={cercandoCitta}
                  disabled={cercandoCitta || citta.trim().length < 3}
                >
                  <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinecap="round" aria-hidden="true">
                    <circle cx="10.5" cy="10.5" r="6.5" />
                    <path d="m15.5 15.5 5 5" />
                  </svg>
                </button>
              </div>
            </form>
          )}
          {messaggioPosizione && <p role="status">{messaggioPosizione}</p>}
        </div>
      </Vetrina>
      <div className={styles.pagina}>
      {utente && !utente.emailVerificata && (
        <p role="status" className={styles.avviso}>
          Conferma la tua email: ti abbiamo scritto un link a <strong>{utente.email}</strong>. Ti servirà per
          pubblicare eventi.{' '}
          <button type="button" onClick={rimandaEmail} disabled={reinvio.stato === 'invio'}>
            Rimandami l’email
          </button>
          {reinvio.messaggio && <span> {reinvio.messaggio}</span>}
        </p>
      )}

      {seguiti && seguiti.contenuto.length > 0 && (
        <section aria-labelledby="titolo-seguiti">
          <h2 id="titolo-seguiti">Dai profili che segui</h2>
          <ul className={styles.elenco}>
            {seguiti.contenuto.slice(0, 3).map((evento) => (
              <SchedaEvento key={evento.id} evento={evento} />
            ))}
          </ul>
        </section>
      )}

      <div className={styles.testata}>
        <h2>Tutti gli eventi</h2>
        {utente ? (
          <Link to="/eventi/nuovo" className={styles.pubblica}>
            Pubblica un evento
          </Link>
        ) : (
          <span>
            <Link to="/registrati">Crea un account</Link> per pubblicare i tuoi.
          </span>
        )}
      </div>
      <section aria-label="Filtri" className={styles.filtri}>
        <div role="search" className={styles.cercaParola}>
          <label>
            <span className={styles.nascostoAgliOcchi}>Cerca un evento</span>
            <input
              type="search"
              value={parola}
              onChange={(e) => setParola(e.target.value)}
              placeholder="Cerca per titolo o luogo: jazz, Navigli, mercatino…"
              maxLength={100}
              enterKeyHint="search"
            />
          </label>
        </div>
        <div role="group" aria-label="Categorie" className={styles.chip}>
          {(categorie ?? []).map((c) => (
            <button
              key={c.id}
              type="button"
              aria-pressed={categorieScelte.includes(c.slug)}
              onClick={() => alternaCategoria(c.slug)}
              className={styles.filtro}
            >
              {c.nome}
            </button>
          ))}
        </div>
        <div className={styles.selettori}>
          <label>
            Quando{' '}
            <select value={quando} onChange={(e) => cambia(setQuando)(e.target.value)}>
              <option value="sempre">Quando vuoi</option>
              <option value="stasera">Stasera</option>
              <option value="weekend">Questo weekend</option>
              <option value="date">Scegli le date…</option>
            </select>
          </label>
          {quando === 'date' && (
            <>
              <label>
                Dal{' '}
                <input type="date" value={dalGiorno} max={alGiorno || undefined} onChange={(e) => cambia(setDalGiorno)(e.target.value)} />
              </label>
              <label>
                Al{' '}
                <input type="date" value={alGiorno} min={dalGiorno || undefined} onChange={(e) => cambia(setAlGiorno)(e.target.value)} />
              </label>
            </>
          )}
          <label>
            Prezzo{' '}
            <select value={prezzo} onChange={(e) => cambia(setPrezzo)(e.target.value)}>
              <option value="tutti">Tutti</option>
              <option value="gratis">Gratis</option>
              <option value="10">Fino a 10 €</option>
              <option value="20">Fino a 20 €</option>
            </select>
          </label>
          <div role="group" aria-label="Come vedere gli eventi" className={styles.vista}>
            <button type="button" aria-pressed={vista === 'elenco'} onClick={() => setVista('elenco')}>
              Elenco
            </button>
            <button type="button" aria-pressed={vista === 'mappa'} onClick={() => setVista('mappa')}>
              Mappa
            </button>
          </div>
        </div>
      </section>

      {vista === 'mappa' && (
        <>
          {caricoMappa && <p role="status">Carico la mappa…</p>}
          {erroreMappa && <p role="alert" className={styles.errore}>Non riesco a caricare la mappa. Riprova tra poco.</p>}
          {punti && punti.length === 0 && <p className={styles.vuoto}>Nessun evento da mostrare sulla mappa. Prova a cambiare i filtri.</p>}
          {punti && punti.length > 0 && (
            <>
              <p role="status" className={styles.contaPunti}>
                {punti.length} {punti.length === 1 ? 'evento' : 'eventi'} sulla mappa. Tocca una puntina per vedere i dettagli.
              </p>
              <Suspense fallback={<p>Carico la mappa…</p>}>
                <MappaEventi punti={punti} />
              </Suspense>
            </>
          )}
        </>
      )}

      {vista === 'elenco' && isPending && (
        <>
          <p role="status" className={styles.nascostoAgliOcchi}>
            Carico gli eventi…
          </p>
          <ul className={styles.elenco} aria-hidden="true">
            <li className={styles.segnaposto} />
            <li className={styles.segnaposto} />
            <li className={styles.segnaposto} />
          </ul>
        </>
      )}
      {vista === 'elenco' && isError && (
        <p role="alert" className={styles.errore}>
          Non riesco a caricare gli eventi.{' '}
          <button type="button" onClick={() => refetch()}>
            Riprova
          </button>
        </p>
      )}
      {vista === 'elenco' && data && eventi.length === 0 && (
        <p className={styles.vuoto}>Nessun evento trovato. Prova a cambiare i filtri{utente ? ' o pubblica il primo!' : '.'}</p>
      )}
      {vista === 'elenco' && eventi.length > 0 && (
        <ul className={styles.elenco} aria-busy={isFetching}>
          {eventi.map((evento) => (
            <SchedaEvento key={evento.id} evento={evento} />
          ))}
        </ul>
      )}
      {vista === 'elenco' && data && data.totalePagine > 1 && (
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
