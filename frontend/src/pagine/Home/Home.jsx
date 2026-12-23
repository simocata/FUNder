import { lazy, Suspense, useEffect, useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import * as api from '../../api/auth.js'
import * as apiEventi from '../../api/eventi.js'
import { cercaLuogo, cittaDi } from '../../api/geocodifica.js'
import * as apiProfili from '../../api/profili.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import { MenuLuoghi } from '../../componenti/CampoLuogo/MenuLuoghi.jsx'
import { useMenuLuoghi } from '../../componenti/CampoLuogo/useMenuLuoghi.js'
import RigaScorrevole from '../../componenti/RigaScorrevole/RigaScorrevole.jsx'
import Vetrina from '../../componenti/Vetrina/Vetrina.jsx'
import { gruppoDelGiorno, intervalloDate, intervalloQuando } from '../../utilita/date.js'
import { useTitolo } from '../../utilita/useTitolo.js'
import styles from './Home.module.css'

// La mappa con tutte le puntine (e Leaflet) si scarica solo quando si sceglie la vista a mappa
const MappaEventi = lazy(() => import('../../componenti/MappaEventi/MappaEventi.jsx'))

// La home: filtri + elenco degli eventi in programma.
export default function Home() {
  const { utente } = useAutenticazione()
  useTitolo(null)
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

  function azzeraFiltri() {
    setCategorieScelte([])
    setPrezzo('tutti')
    setQuando('sempre')
    setParola('')
    setParolaCercata('')
    setVicino(null)
    setPagina(0)
  }

  // Ogni volta che cambia un filtro si riparte dalla prima pagina
  const cambia = (imposta) => (valore) => {
    imposta(valore)
    setPagina(0)
  }

  // Porta ai risultati DOPO che la pagina si è ridisegnata (con un filtro le righe speciali spariscono
  // e i risultati salgono: scorrendo subito si finirebbe troppo in basso)
  const vaiAiRisultati = () =>
    requestAnimationFrame(() =>
      requestAnimationFrame(() =>
        document.getElementById('risultati')?.scrollIntoView({ behavior: 'smooth', block: 'start' }),
      ),
    )

  function usaLaMiaPosizione() {
    setCitta('')
    setParolaCercata(parola.trim())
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
        vaiAiRisultati()
        // Appena si sa il nome della città prende il posto di "la tua posizione"; se non si sa, pazienza
        cittaDi(lat, lng)
          .then(({ nome }) => setVicino((v) => (v?.lat === lat && v?.lng === lng ? { ...v, etichetta: nome } : v)))
          .catch(() => {})
      },
      () => setMessaggioPosizione('Non riesco a leggere la tua posizione: scrivi una città.'),
    )
  }

  // Un luogo scelto dal menu del campo «Dove»: si cerca subito lì, senza premere la lente
  function scegliLuogo(voce) {
    setParolaCercata(parola.trim())
    setMessaggioPosizione('')
    cambia(setVicino)({ lat: voce.latitudine, lng: voce.longitudine, etichetta: voce.nome || voce.indirizzo })
    setCitta('')
    vaiAiRisultati()
  }

  const dove = useMenuLuoghi({ valore: citta, onScelta: scegliLuogo, onPosizione: usaLaMiaPosizione, apriAlClic: true })

  // Il pulsante con la lente: cerca subito la parola e, se c'è, la città; poi porta ai risultati
  async function cerca(evento) {
    evento.preventDefault()
    dove.chiudi()
    setParolaCercata(parola.trim())
    setPagina(0)
    if (citta.trim().length < 3) {
      vaiAiRisultati()
      return
    }
    setCercandoCitta(true)
    setMessaggioPosizione('')
    try {
      const trovata = await cercaLuogo(citta.trim())
      cambia(setVicino)({ lat: trovata.latitudine, lng: trovata.longitudine, etichetta: citta.trim() })
      setCitta('')
      vaiAiRisultati()
    } catch (e) {
      setMessaggioPosizione(e.message)
    } finally {
      setCercandoCitta(false)
    }
  }

  // "Dai profili che segui": solo per chi è loggato, e solo se c'è qualcosa da mostrare
  const { data: seguiti } = useQuery({
    queryKey: ['eventi', 'seguiti'],
    queryFn: () => apiProfili.eventiSeguiti(0),
    enabled: Boolean(utente),
  })

  // Le righe speciali si vedono solo senza filtri: con un filtro si guarda l'elenco
  const senzaFiltri = !parolaCercata && categorieScelte.length === 0 && prezzo === 'tutti' && quando === 'sempre' && !vicino
  const { data: popolari } = useQuery({ queryKey: ['eventi', 'popolari'], queryFn: apiEventi.popolari, enabled: senzaFiltri })
  const { data: perTe } = useQuery({
    queryKey: ['eventi', 'per-te', utente?.username],
    queryFn: apiEventi.perTe,
    enabled: Boolean(utente) && senzaFiltri,
  })

  const eventi = data?.contenuto ?? []
  // L'elenco a gruppi: "Oggi", "Domani", "Questo weekend", ... (gli eventi arrivano già in ordine di data;
  // cercando "vicino a me" sono in ordine di distanza, e allora niente gruppi)
  const perGiorno = []
  for (const evento of eventi) {
    const nome = vicino ? 'Vicino a te' : gruppoDelGiorno(evento.inizio)
    if (perGiorno.at(-1)?.nome !== nome) perGiorno.push({ nome, nomi: [nome], eventi: [] })
    perGiorno.at(-1).eventi.push(evento)
  }
  // Una riga con 1-2 schede sembra vuota: si unisce alla successiva ("Oggi, domani e questo weekend")
  const gruppi = []
  for (const g of perGiorno) {
    const ultimo = gruppi.at(-1)
    if (ultimo && ultimo.eventi.length < MINIMO_PER_RIGA) {
      ultimo.nomi.push(g.nome)
      ultimo.eventi.push(...g.eventi)
    } else {
      gruppi.push({ ...g, nomi: [...g.nomi], eventi: [...g.eventi] })
    }
  }
  for (const g of gruppi) g.nome = unisciNomi(g.nomi)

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
            <form onSubmit={cerca} className={styles.cittaForm} role="search" aria-label="Cerca eventi">
              <div className={styles.barra}>
                <label className={styles.campoCosa}>
                  <span className={styles.etichettaBarra}>Cosa</span>
                  <input
                    type="search"
                    value={parola}
                    onChange={(e) => setParola(e.target.value)}
                    placeholder="Jazz, mercatino, aperitivo…"
                    enterKeyHint="search"
                    maxLength={100}
                  />
                </label>
                <div className={styles.campoDove}>
                  <label>
                    <span className={styles.etichettaBarra}>Dove</span>
                    <input
                      type="text"
                      {...dove.casella}
                      value={citta}
                      onChange={(e) => {
                        dove.scritto()
                        setCitta(e.target.value)
                      }}
                      placeholder="Città o indirizzo"
                      enterKeyHint="search"
                      maxLength={100}
                    />
                  </label>
                  {citta && (
                    <button
                      type="button"
                      className={styles.svuota}
                      aria-label="Svuota il campo Dove"
                      onClick={() => setCitta('')}
                    >
                      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" aria-hidden="true">
                        <circle cx="12" cy="12" r="9" />
                        <path d="m9 9 6 6m0-6-6 6" />
                      </svg>
                    </button>
                  )}
                  <MenuLuoghi {...dove.menu} className={styles.menuDove} />
                </div>
                <button
                  type="submit"
                  className={styles.lente}
                  aria-label={cercandoCitta ? 'Cerco…' : 'Cerca'}
                  aria-busy={cercandoCitta}
                  disabled={cercandoCitta}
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

      {senzaFiltri && (
        <>
          <Striscia id="titolo-seguiti" titolo="Dai profili che segui" eventi={seguiti?.contenuto} />
          <Striscia id="titolo-per-te" titolo="Per te" sottotitolo="Scelti in base a quello che salvi e a dove vai" eventi={perTe} />
          <Striscia id="titolo-popolari" titolo="I più popolari questa settimana" sottotitolo="I più salvati, con più «Ci vado», iscritti e visite" eventi={popolari} />
        </>
      )}

      <div className={styles.testata} id="risultati">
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
        <div className={styles.selettori}>
          {parolaCercata && (
            <p className={styles.parolaAttiva}>
              Cerchi «{parolaCercata}»{' '}
              <button type="button" onClick={() => { setParola(''); setParolaCercata(''); setPagina(0) }}>
                Togli
              </button>
            </p>
          )}
          <label>
            Categoria{' '}
            <select
              value={categorieScelte[0] ?? ''}
              onChange={(e) => cambia(setCategorieScelte)(e.target.value ? [e.target.value] : [])}
            >
              <option value="">Tutte</option>
              {(categorie ?? []).map((c) => (
                <option key={c.id} value={c.slug}>
                  {c.nome}
                </option>
              ))}
            </select>
          </label>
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
        <div className={styles.vuoto}>
          <p className={styles.vuotoTitolo}>Nessun evento con questi filtri</p>
          <p>
            {vicino ? 'Prova ad allargare la distanza, ' : 'Prova '}
            a togliere il prezzo o a scegliere «Quando vuoi».
          </p>
          <p>
            <Pulsante variante="secondario" type="button" onClick={azzeraFiltri}>
              Togli tutti i filtri
            </Pulsante>
          </p>
        </div>
      )}
      {vista === 'elenco' && eventi.length > 0 && (
        <div aria-busy={isFetching}>
          {gruppi.map((g, i) => (
            <section key={g.nome + i} aria-label={g.nome} className={styles.gruppo}>
              <h3 className={styles.nomeGruppo}>
                {g.nome} <span>{g.eventi.length === 1 ? '1 evento' : `${g.eventi.length} eventi`}</span>
              </h3>
              {/* Una riga per giorno che si scorre di lato: la pagina resta corta anche con tanti eventi */}
              <RigaScorrevole eventi={g.eventi} />
            </section>
          ))}
        </div>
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

const MINIMO_PER_RIGA = 3

// ["Oggi", "Domani", "Questo weekend"] → "Oggi, domani e questo weekend"
function unisciNomi(nomi) {
  const [primo, ...altri] = nomi
  if (altri.length === 0) return primo
  const minuscoli = altri.map((n) => n.charAt(0).toLowerCase() + n.slice(1))
  return [primo, ...minuscoli.slice(0, -1)].join(', ') + ' e ' + minuscoli.at(-1)
}

// Una riga di schede che si scorre di lato (sul telefono col dito). Non si vede se è vuota.
function Striscia({ id, titolo, sottotitolo, eventi }) {
  if (!eventi || eventi.length === 0) return null
  return (
    <section aria-labelledby={id} className={styles.striscia}>
      <h2 id={id}>{titolo}</h2>
      {sottotitolo && <p className={styles.sottotitolo}>{sottotitolo}</p>}
      <RigaScorrevole eventi={eventi.slice(0, 8)} />
    </section>
  )
}
