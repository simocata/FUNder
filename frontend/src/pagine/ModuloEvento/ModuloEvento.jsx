import { lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import * as api from '../../api/eventi.js'
import { cercaLuogo } from '../../api/geocodifica.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import CampoLuogo from '../../componenti/CampoLuogo/CampoLuogo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import SchedaEvento from '../../componenti/SchedaEvento/SchedaEvento.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import stiliFoto from './ModuloEvento.module.css'
import { cancellaBozza, leggiBozza, salvaBozza } from '../../utilita/bozze.js'
import { eventoFinito, inputDaIso, isoDaInput } from '../../utilita/date.js'
import { riduciFoto } from '../../utilita/riduciFoto.js'
import { useAvvisoUscita } from '../../utilita/useAvvisoUscita.js'
import { useTitolo } from '../../utilita/useTitolo.js'
import { controllaEvento } from './controllaEvento.js'

// La mappa (e la libreria Leaflet) si scarica solo quando serve
const Mappa = lazy(() => import('../../componenti/Mappa/Mappa.jsx'))

const MAX_CATEGORIE = 3
const MAX_FOTO = 3
const MAX_BYTE_FOTO = 5 * 1024 * 1024
const LATO_FOTO = 2048 // le foto più grandi si rimpiccioliscono prima di inviarle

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
  postiLimitati: false,
  partecipazione: 'sondaggio', // nessuna | sondaggio | iscrizione
  postiMassimi: '',
  ripeti: false,
  ripetizioni: '4',
}

// Pubblica un evento nuovo (/eventi/nuovo) oppure modifica uno esistente (/eventi/:id/modifica).
export default function ModuloEvento() {
  const { id } = useParams()
  const modifica = id !== undefined
  const { utente } = useAutenticazione()
  useTitolo(modifica ? 'Modifica evento' : 'Pubblica un evento')
  // "Duplica": /eventi/nuovo?copiaDa=ID parte da un evento già pubblicato (del tutto uguale, tranne la data)
  const [parametri] = useSearchParams()
  const copiaDa = modifica ? null : parametri.get('copiaDa')

  const { data: esistente, isPending, error } = useQuery({
    queryKey: ['evento', id ?? copiaDa],
    queryFn: () => api.dettaglioEvento(id ?? copiaDa),
    enabled: modifica || Boolean(copiaDa),
  })

  if (copiaDa && isPending) return <main className={styles.pagina}>Carico l’evento da copiare…</main>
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
  return (
    <FormEvento
      key={id ?? `nuovo-${copiaDa}`}
      id={id}
      iniziale={esistente && modifica ? daEvento(esistente) : esistente && !error ? daCopia(esistente) : vuoto}
      fotoIniziali={modifica ? (esistente?.foto ?? []) : []}
      fotoDaCopiare={!modifica && esistente && !error ? esistente.foto : []}
      copiaDi={!modifica && esistente && !error ? esistente.titolo : null}
      finito={modifica && eventoFinito(esistente)}
      utente={utente}
    />
  )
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
    postiLimitati: evento.postiLimitati,
    partecipazione: evento.iscrizioniAperte ? 'iscrizione' : evento.chiediPartecipazione ? 'sondaggio' : 'nessuna',
    postiMassimi: evento.postiMassimi == null ? '' : String(evento.postiMassimi),
    ripeti: false,
    ripetizioni: '4',
  }
}

// Una copia: tutto uguale, ma la data va scelta di nuovo
function daCopia(evento) {
  return { ...daEvento(evento), inizio: '', fine: '' }
}

function FormEvento({ id, iniziale, fotoIniziali, fotoDaCopiare = [], copiaDi = null, finito = false, utente }) {
  const modifica = id !== undefined
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  // Un evento nuovo (non una copia) riparte dalla bozza, se c'è
  const usaBozza = !modifica && !copiaDi
  const [bozza] = useState(() => (usaBozza ? leggiBozza(utente.id) : null))
  const [bozzaRipresa, setBozzaRipresa] = useState(bozza !== null)
  const [dati, setDati] = useState(() => (bozza ? { ...vuoto, ...bozza } : iniziale))
  const [sopra, setSopra] = useState(false) // una foto trascinata sopra la zona delle foto
  const [errori, setErrori] = useState({}) // { campo: messaggio }, tutti insieme; "generale" se non riguarda un campo
  const [invii, setInvii] = useState(0) // quante volte il modulo è tornato indietro con errori
  const [posizione, setPosizione] = useState('')
  const [cercando, setCercando] = useState(false)
  const [fotoTenute, setFotoTenute] = useState(fotoIniziali) // foto già pubblicate (in modifica)
  const [nuoveFoto, setNuoveFoto] = useState([]) // [{ file, anteprima }]
  const [preparo, setPreparo] = useState(false) // sta rimpicciolendo le foto appena scelte
  const anteprime = useRef([])
  const uscito = useRef(false)
  const modulo = useRef(null)

  function respingi(nuovi) {
    setErrori(nuovi)
    setInvii((n) => n + 1)
  }

  // Quando il modulo torna indietro, la pagina va dritta al primo punto sbagliato (e il cursore nella casella)
  useEffect(() => {
    const punto = invii > 0 && modulo.current.querySelector('[aria-invalid="true"], [data-errore]')
    if (!punto) return
    const calmo = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    punto.scrollIntoView({ block: 'center', behavior: calmo ? 'auto' : 'smooth' })
    punto.focus({ preventScroll: true })
  }, [invii])

  // L'email può essere stata confermata in un'altra scheda: richiediamo "chi sono?" prima di avvisare a vuoto
  useEffect(() => {
    if (!utente.emailVerificata) queryClient.invalidateQueries({ queryKey: ['io'] })
  }, [utente.emailVerificata, queryClient])

  // Duplicando, anche le foto passano al nuovo evento: le scarichiamo e le trattiamo come foto appena scelte
  useEffect(() => {
    let annullato = false
    Promise.all(
      fotoDaCopiare.map(async (f) => {
        const risposta = await fetch(f.url)
        const blob = await risposta.blob()
        return new File([blob], `foto-${f.id}.jpg`, { type: blob.type || 'image/jpeg' })
      }),
    )
      .then((file) => {
        if (annullato) return
        const nuove = file.map((f) => {
          const anteprima = URL.createObjectURL(f)
          anteprime.current.push(anteprima)
          return { file: f, anteprima }
        })
        setNuoveFoto(nuove)
      })
      .catch(() => {}) // se non si riesce, si sceglieranno a mano
    return () => {
      annullato = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // La bozza si salva da sola mezzo secondo dopo l'ultima modifica
  useEffect(() => {
    if (!usaBozza) return
    const attesa = setTimeout(() => salvaBozza(utente.id, dati), 500)
    return () => clearTimeout(attesa)
  }, [dati, usaBozza, utente.id])

  // Modificando (o copiando) un evento la bozza non c'è: uscendo senza salvare si perderebbe tutto
  const salvato = useRef(false)
  const [allInizio] = useState(() => JSON.stringify(iniziale))
  const cambiato =
    !usaBozza &&
    (JSON.stringify(dati) !== allInizio || (modifica && (nuoveFoto.length > 0 || fotoTenute.length !== fotoIniziali.length)))
  const daChiedere = useCallback(() => cambiato && !salvato.current, [cambiato])
  useAvvisoUscita(daChiedere, 'Hai delle modifiche non salvate. Vuoi uscire e perderle?')

  function ricomincia() {
    cancellaBozza(utente.id)
    setDati(vuoto)
    setErrori({})
    setBozzaRipresa(false)
  }

  // Le anteprime sono indirizzi temporanei del browser: li rilasciamo quando si esce dalla pagina
  useEffect(() => () => anteprime.current.forEach((url) => URL.revokeObjectURL(url)), [])

  // Uscendo mentre le foto si preparano, quelle ancora in arrivo non servono più
  useEffect(() => {
    uscito.current = false
    return () => {
      uscito.current = true
    }
  }, [])

  const { data: categorie } = useQuery({ queryKey: ['categorie'], queryFn: api.categorie, staleTime: 5 * 60_000 })

  const invio = useMutation({
    mutationFn: (corpo) =>
      modifica
        ? api.modificaEvento(id, corpo, nuoveFoto.map((f) => f.file), fotoTenute.map((f) => f.id))
        : api.creaEvento(corpo, nuoveFoto.map((f) => f.file)),
    onSuccess: (evento) => {
      if (usaBozza) cancellaBozza(utente.id)
      salvato.current = true
      queryClient.setQueryData(['evento', String(evento.id)], evento)
      queryClient.invalidateQueries({ queryKey: ['eventi'] })
      queryClient.invalidateQueries({ queryKey: ['mieiEventi'] })
      navigate(`/eventi/${evento.id}`, { replace: true })
    },
    onError: (e, corpo) => {
      // Togliere l'iscrizione cancella chi si è già iscritto: si fa solo dopo un sì
      if (e.codice === 'CI_SONO_ISCRITTI' && window.confirm(`${e.message}.\n\nVuoi continuare?`)) {
        invio.mutate({ ...corpo, togliIscritti: true })
        return
      }
      respingi({ [e.campo ?? 'generale']: e.message })
    },
  })

  // Correggendo un campo, il suo errore se ne va
  const togliErrori = (...campi) =>
    setErrori((tutti) => (campi.some((c) => tutti[c]) ? Object.fromEntries(Object.entries(tutti).filter(([c]) => !campi.includes(c))) : tutti))
  const cambia = (campo) => (valore) => {
    setDati((d) => ({ ...d, [campo]: valore }))
    togliErrori(campo, ...(campo === 'inizio' ? ['fine'] : campo === 'partecipazione' ? ['iscrizione', 'postiMassimi'] : []))
  }
  const erroreDi = (campo) => errori[campo]

  function alternaCategoria(idCategoria) {
    togliErrori('categorie')
    setDati((d) => ({
      ...d,
      categorie: d.categorie.includes(idCategoria)
        ? d.categorie.filter((c) => c !== idCategoria)
        : [...d.categorie, idCategoria],
    }))
  }

  function aggiungiFoto(evento) {
    const scelte = Array.from(evento.target.files)
    evento.target.value = '' // si può riscegliere lo stesso file
    aggiungiFile(scelte)
  }

  // Foto trascinate dal computer sulla zona delle foto
  function lasciaFoto(evento) {
    evento.preventDefault()
    setSopra(false)
    aggiungiFile(Array.from(evento.dataTransfer.files))
  }

  // Una alla volta: aperte, le foto grandi occupano molta memoria. Ognuna compare appena è pronta.
  async function aggiungiFile(scelte) {
    if (preparo) return
    let posti = MAX_FOTO - fotoTenute.length - nuoveFoto.length
    let messaggio = null
    togliErrori('foto')
    setPreparo(true)
    for (const file of scelte) {
      if (posti === 0) {
        messaggio = `Puoi mettere al massimo ${MAX_FOTO} foto.`
        break
      }
      try {
        const pronta = await riduciFoto(file, LATO_FOTO, MAX_BYTE_FOTO)
        if (uscito.current) return
        const anteprima = URL.createObjectURL(pronta)
        anteprime.current.push(anteprima)
        setNuoveFoto((attuali) => [...attuali, { file: pronta, anteprima }])
        posti -= 1
      } catch (e) {
        messaggio = e.message
      }
    }
    setPreparo(false)
    if (messaggio) setErrori((tutti) => ({ ...tutti, foto: messaggio }))
  }

  function togliNuovaFoto(anteprima) {
    URL.revokeObjectURL(anteprima)
    setNuoveFoto((attuali) => attuali.filter((f) => f.anteprima !== anteprima))
  }

  const coordinata = (testo) => (testo === '' || Number.isNaN(Number(testo)) ? null : Number(testo))

  function scegliPosizione(lat, lng) {
    setDati((d) => ({ ...d, latitudine: lat.toFixed(6), longitudine: lng.toFixed(6) }))
    togliErrori('latitudine', 'longitudine')
    setPosizione('')
  }

  // Un luogo scelto dal menu riempie l'indirizzo e mette la puntina; il nome solo se serve
  function scegliLuogo(voce, daNome) {
    setDati((d) => ({
      ...d,
      luogo: voce.nome && (daNome || !d.luogo) ? voce.nome : d.luogo,
      indirizzo: voce.indirizzo,
      latitudine: voce.latitudine.toFixed(6),
      longitudine: voce.longitudine.toFixed(6),
    }))
    togliErrori('luogo', 'indirizzo', 'latitudine', 'longitudine')
    setPosizione('Luogo trovato: se la puntina non è nel punto giusto, trascinala.')
  }

  // "Trova sulla mappa": il backend chiede a Nominatim (OpenStreetMap) dove sta l'indirizzo
  async function trovaSullaMappa() {
    const testo = [dati.indirizzo, dati.luogo].filter(Boolean).join(', ').trim()
    if (testo.length < 3) {
      setPosizione('Scrivi prima l’indirizzo.')
      return
    }
    setCercando(true)
    setPosizione('')
    try {
      // Prima l'indirizzo da solo (più preciso); se non si trova, indirizzo e nome del luogo insieme
      const trovato = await cercaLuogo(dati.indirizzo.trim().length >= 3 ? dati.indirizzo.trim() : testo)
      scegliPosizione(trovato.latitudine, trovato.longitudine)
      setPosizione('Trovato! Se la puntina non è nel punto giusto, trascinala.')
    } catch (e) {
      setPosizione(e.message)
    } finally {
      setCercando(false)
    }
  }

  function usaLaMiaPosizione() {
    if (!navigator.geolocation) {
      setPosizione('Il tuo browser non sa dirci dove sei.')
      return
    }
    setPosizione('Cerco la tua posizione…')
    navigator.geolocation.getCurrentPosition(
      (p) => {
        scegliPosizione(p.coords.latitude, p.coords.longitude)
        setPosizione('Posizione impostata.')
      },
      () => setPosizione('Non riesco a leggere la posizione: usa «Trova sulla mappa» o tocca la mappa.'),
    )
  }

  function invia(evento) {
    evento.preventDefault()
    const trovati = controllaEvento(dati, {
      inizioDiPrima: modifica ? iniziale.inizio : null,
      quanteFoto: fotoTenute.length + nuoveFoto.length,
    })
    if (Object.keys(trovati).length > 0) {
      respingi(trovati)
      return
    }
    setErrori({})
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
      postiLimitati: dati.postiLimitati,
      chiediPartecipazione: dati.partecipazione === 'sondaggio',
      iscrizione: dati.partecipazione === 'iscrizione',
      postiMassimi: dati.partecipazione === 'iscrizione' && dati.postiMassimi !== '' ? Number(dati.postiMassimi) : null,
      ripetizioni: !modifica && dati.ripeti ? Number(dati.ripetizioni) || 0 : 0,
    })
  }

  // L'anteprima: la scheda come la vedranno gli altri nell'elenco, aggiornata mentre si scrive
  const inizioAnteprima = dati.inizio && !Number.isNaN(new Date(dati.inizio).getTime()) ? new Date(dati.inizio).toISOString() : new Date().toISOString()
  const anteprima = {
    id: 0,
    titolo: dati.titolo.trim() || 'Il titolo del tuo evento',
    inizio: inizioAnteprima,
    luogo: dati.luogo.trim() || 'Il luogo',
    prezzo: dati.prezzo === '' || Number.isNaN(Number(dati.prezzo)) ? 0 : Number(dati.prezzo),
    categorie: (categorie ?? []).filter((c) => dati.categorie.includes(c.id)),
    foto: [...fotoTenute, ...nuoveFoto.map((f) => ({ miniatura: f.anteprima }))].slice(0, 1),
    cuori: 0,
    ciVanno: 0,
    postiLimitati: dati.postiLimitati,
    iscrizioniAperte: false,
    visibile: true,
    creatoIl: new Date().toISOString(),
    distanzaKm: null,
  }

  // Errori su campi che non hanno una casella propria (es. un codice senza campo) li mostriamo in alto
  const campiConCasella = ['titolo', 'descrizione', 'inizio', 'fine', 'luogo', 'indirizzo', 'latitudine', 'longitudine', 'prezzo', 'linkEsterno', 'categorie', 'foto', 'postiMassimi', 'ripetizioni', 'iscrizione']
  const erroreAltrove = Object.entries(errori).find(([campo]) => !campiConCasella.includes(campo))?.[1]
  const quanti = Object.keys(errori).length

  return (
    <main className={stiliFoto.pagina}>
      <h1>{modifica ? 'Modifica evento' : 'Pubblica un evento'}</h1>
      {bozzaRipresa && (
        <p role="status" className={stiliFoto.bozza}>
          Abbiamo ripreso la bozza che non avevi ancora pubblicato (le foto vanno scelte di nuovo).{' '}
          <button type="button" onClick={ricomincia}>
            Ricomincia da zero
          </button>
        </p>
      )}
      {copiaDi && (
        <p role="status" className={styles.link}>
          Stai copiando «{copiaDi}»: scegli la nuova data e cambia quello che serve.
        </p>
      )}
      {!utente.emailVerificata && (
        <p role="alert" className={styles.erroreGenerale}>
          Per pubblicare devi prima confermare la tua email: apri il link che ti abbiamo scritto.
        </p>
      )}
      <div className={stiliFoto.impaginazione}>
      <form ref={modulo} onSubmit={invia} className={`${styles.modulo} ${stiliFoto.modulo}`} noValidate>
        {erroreAltrove && (
          <p role="alert" className={styles.erroreGenerale} tabIndex={-1} data-errore>
            {erroreAltrove}
          </p>
        )}
        {!erroreAltrove && quanti > 1 && (
          <p role="alert" className={styles.erroreGenerale}>
            Ci sono {quanti} cose da sistemare: le trovi segnate in rosso.
          </p>
        )}
        <section className={stiliFoto.sezione} aria-labelledby="passo-1">
        <h2 id="passo-1"><span aria-hidden="true">1</span> Cos’è</h2>
        <Campo etichetta="Titolo" valore={dati.titolo} onChange={cambia('titolo')} errore={erroreDi('titolo')} maxLength={100} required />
        <Campo
          etichetta="Descrizione (facoltativa)"
          tipo="textarea"
          valore={dati.descrizione}
          onChange={cambia('descrizione')}
          errore={erroreDi('descrizione')}
          maxLength={2000}
        />
        </section>
        <section className={stiliFoto.sezione} aria-labelledby="passo-2">
        <h2 id="passo-2"><span aria-hidden="true">2</span> Quando</h2>
        {finito && (
          <p className={stiliFoto.nota}>
            L’evento è finito: puoi correggere il resto, ma la data non si cambia più. Per rifarlo{' '}
            <Link to={`/eventi/nuovo?copiaDa=${id}`}>duplicalo</Link>.
          </p>
        )}
        <Campo etichetta="Inizio" tipo="datetime-local" valore={dati.inizio} onChange={cambia('inizio')} errore={erroreDi('inizio')} disabled={finito} required />
        <Campo
          etichetta="Fine (facoltativa)"
          tipo="datetime-local"
          valore={dati.fine}
          onChange={cambia('fine')}
          errore={erroreDi('fine')}
          min={dati.inizio || undefined}
          disabled={finito}
          aiuto={finito ? undefined : 'Se la lasci vuota, contiamo 6 ore dall’inizio: poi l’evento risulta finito e si possono lasciare le recensioni.'}
        />
        {!modifica && (
          <fieldset>
            <legend>Si ripete?</legend>
            <label>
              <input type="checkbox" checked={dati.ripeti} onChange={(e) => cambia('ripeti')(e.target.checked)} /> Ripeti ogni settimana, alla stessa ora
            </label>
            {dati.ripeti && (
              <Campo
                etichetta="Quante altre volte?"
                tipo="number"
                min="1"
                max="12"
                step="1"
                valore={dati.ripetizioni}
                onChange={cambia('ripetizioni')}
                errore={erroreDi('ripetizioni')}
                aiuto={`Verranno pubblicati ${1 + (Number(dati.ripetizioni) || 0)} eventi in tutto, uno a settimana. Poi ognuno si modifica o si cancella da solo.`}
              />
            )}
          </fieldset>
        )}
        </section>
        <section className={stiliFoto.sezione} aria-labelledby="passo-3">
        <h2 id="passo-3"><span aria-hidden="true">3</span> Dove</h2>
        <CampoLuogo etichetta="Nome del luogo" valore={dati.luogo} onChange={cambia('luogo')} onScelta={(voce) => scegliLuogo(voce, true)} errore={erroreDi('luogo')} maxLength={100} aiuto="Es. Pub Da Mario" required />
        <CampoLuogo etichetta="Indirizzo" valore={dati.indirizzo} onChange={cambia('indirizzo')} onScelta={(voce) => scegliLuogo(voce, false)} errore={erroreDi('indirizzo')} maxLength={200} aiuto="Es. Via Roma 12, Milano" required />
        <div aria-label="Posizione sulla mappa" role="group">
          <p className={styles.link}>
            <Pulsante type="button" variante="secondario" onClick={trovaSullaMappa} disabled={cercando}>
              {cercando ? 'Cerco…' : 'Trova sulla mappa'}
            </Pulsante>{' '}
            <Pulsante type="button" variante="secondario" onClick={usaLaMiaPosizione}>
              Usa la mia posizione
            </Pulsante>
          </p>
          {posizione && <p role="status">{posizione}</p>}
          <Suspense fallback={<p>Carico la mappa…</p>}>
            <Mappa
              latitudine={coordinata(dati.latitudine)}
              longitudine={coordinata(dati.longitudine)}
              onScegli={scegliPosizione}
              descrizione="Mappa per scegliere il luogo dell'evento"
            />
          </Suspense>
          <p className={styles.link}>Trascina la puntina (o tocca la mappa) per mettere il luogo nel punto esatto.</p>
          {(erroreDi('latitudine') || erroreDi('longitudine')) && (
            <p role="alert" className={styles.erroreGenerale} tabIndex={-1} data-errore>
              {erroreDi('latitudine') || erroreDi('longitudine')}
            </p>
          )}
        </div>
        </section>
        <section className={stiliFoto.sezione} aria-labelledby="passo-4">
        <h2 id="passo-4"><span aria-hidden="true">4</span> Prezzo e partecipazione</h2>
        <Campo etichetta="Prezzo in € (0 se è gratis)" tipo="number" step="0.01" min="0" valore={dati.prezzo} onChange={cambia('prezzo')} errore={erroreDi('prezzo')} required />
        <fieldset>
          <legend>Chi può partecipare</legend>
          {[
            [false, 'Aperto a tutti'],
            [true, 'Posti limitati'],
          ].map(([valore, etichetta]) => (
            <label key={etichetta} style={{ display: 'inline-flex', gap: 6, marginRight: 16, minHeight: 36, alignItems: 'center' }}>
              <input type="radio" name="accesso" checked={dati.postiLimitati === valore} onChange={() => cambia('postiLimitati')(valore)} />
              {etichetta}
            </label>
          ))}
        </fieldset>
        <fieldset>
          <legend>Chi partecipa</legend>
          {[
            ['nessuna', 'Niente'],
            ['sondaggio', "Sondaggio «Ci vado» (non vincolante)"],
            ['iscrizione', 'Iscrizione dal sito (senza pagamenti)'],
          ].map(([valore, etichetta]) => (
            <label key={valore} style={{ display: 'flex', gap: 8, alignItems: 'center', minHeight: 36 }}>
              <input type="radio" name="partecipazione" checked={dati.partecipazione === valore} onChange={() => cambia('partecipazione')(valore)} />
              {etichetta}
            </label>
          ))}
          {dati.partecipazione === 'iscrizione' && (
            <>
              <Campo etichetta="Posti massimi (lascia vuoto se sono illimitati)" tipo="number" min="1" max="5000" step="1" valore={dati.postiMassimi} onChange={cambia('postiMassimi')} errore={erroreDi('postiMassimi')} aiuto="Finiti i posti, chi si iscrive va in lista d'attesa. Ti arriva un riepilogo il giorno prima, e dalla dashboard scarichi l'elenco in CSV." />
              <p className={styles.link}>Chi si iscrive vede che nome ed email del suo account arrivano a te.</p>
            </>
          )}
          {erroreDi('iscrizione') && <p role="alert" className={styles.erroreGenerale} tabIndex={-1} data-errore>{erroreDi('iscrizione')}</p>}
        </fieldset>
        </section>
        <section className={stiliFoto.sezione} aria-labelledby="passo-5">
        <h2 id="passo-5"><span aria-hidden="true">5</span> Foto, categorie e link</h2>
        <Campo etichetta="Link (facoltativo)" tipo="url" valore={dati.linkEsterno} onChange={cambia('linkEsterno')} errore={erroreDi('linkEsterno')} maxLength={500} aiuto="Es. https://… per biglietti o informazioni" />
        <fieldset>
          <legend>
            Foto (da 1 a {MAX_FOTO})
          </legend>
          <ul className={stiliFoto.anteprime}>
            {fotoTenute.map((f) => (
              <li key={f.id} className={stiliFoto.anteprima}>
                <img src={f.miniatura} alt="Foto già pubblicata" />
                <button type="button" onClick={() => setFotoTenute((t) => t.filter((x) => x.id !== f.id))}>
                  Togli
                </button>
              </li>
            ))}
            {nuoveFoto.map((f) => (
              <li key={f.anteprima} className={stiliFoto.anteprima}>
                <img src={f.anteprima} alt={`Anteprima di ${f.file.name}`} />
                <button type="button" onClick={() => togliNuovaFoto(f.anteprima)}>
                  Togli
                </button>
              </li>
            ))}
          </ul>
          {fotoTenute.length + nuoveFoto.length < MAX_FOTO && (
            <label
              className={`${stiliFoto.zonaFoto} ${sopra ? stiliFoto.sopra : ''}`}
              onDragOver={(e) => {
                e.preventDefault()
                setSopra(true)
              }}
              onDragLeave={() => setSopra(false)}
              onDrop={lasciaFoto}
            >
              <input type="file" accept="image/jpeg,image/png,image/webp" multiple disabled={preparo} onChange={aggiungiFoto} className={stiliFoto.nascostoAgliOcchi} />
              <strong>{preparo ? 'Preparo le foto…' : 'Trascina qui le foto'}</strong>
              <span>oppure tocca per sceglierle (JPEG, PNG o WebP). Se sono grandi le rimpiccioliamo noi.</span>
            </label>
          )}
          <p role="status" className={stiliFoto.nascostoAgliOcchi}>{preparo ? 'Preparo le foto…' : ''}</p>
          {erroreDi('foto') && (
            <p role="alert" className={styles.erroreGenerale} tabIndex={-1} data-errore>
              {erroreDi('foto')}
            </p>
          )}
        </fieldset>
        <fieldset>
          <legend>Categorie (da 1 a {MAX_CATEGORIE})</legend>
          {(categorie ?? []).map((c) => {
            const scelta = dati.categorie.includes(c.id)
            const casellaDisattivata = !scelta && dati.categorie.length >= MAX_CATEGORIE
            return (
              <label key={c.id} className={stiliFoto.chip}>
                <input type="checkbox" checked={scelta} disabled={casellaDisattivata} onChange={() => alternaCategoria(c.id)} />
                <span>{c.nome}</span>
              </label>
            )
          })}
          {erroreDi('categorie') && (
            <p role="alert" className={styles.erroreGenerale} tabIndex={-1} data-errore>
              {erroreDi('categorie')}
            </p>
          )}
        </fieldset>
        </section>
        <Pulsante type="submit" disabled={invio.isPending || preparo}>
          {preparo ? 'Preparo le foto…' : invio.isPending ? 'Salvo…' : modifica ? 'Salva le modifiche' : 'Pubblica'}
        </Pulsante>
      </form>
      <aside className={stiliFoto.anteprimaLive} aria-label="Anteprima">
        <h2>Anteprima</h2>
        <p>Così apparirà nell’elenco degli eventi.</p>
        <ul inert className={stiliFoto.schedaFinta}>
          <SchedaEvento evento={anteprima} />
        </ul>
      </aside>
      </div>
      <p className={styles.link}>
        <Link to={modifica ? `/eventi/${id}` : '/'}>Annulla</Link>
      </p>
    </main>
  )
}
