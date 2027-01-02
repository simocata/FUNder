import { useEffect, useState } from 'react'
import { focusManager, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from '../api/auth.js'
import { SESSIONE_FINITA } from '../api/client.js'
import { cancellaBozza, cancellaTutteLeBozze } from '../utilita/bozze.js'
import { AutenticazioneContext } from './contesto.js'

const CHIAVE = ['io']

// All'avvio del sito chiede al backend "chi sono?" e tiene la risposta per tutte le pagine.
export default function AutenticazioneProvider({ children }) {
  const queryClient = useQueryClient()

  const richiesta = useQuery({
    queryKey: CHIAVE,
    queryFn: async () => {
      const utente = await api.chiSono()
      // Accesso scaduto: i dati restano finché non si rientra (vedi sotto), altrimenti si perde quello che si stava scrivendo
      return utente ?? queryClient.getQueryData(CHIAVE) ?? null
    },
    staleTime: Infinity, // cambia solo quando facciamo login/logout o verifichiamo l'email
    // Il link di conferma si apre in un'altra scheda: tornando qui si richiede, così si può subito partecipare e commentare
    refetchOnWindowFocus: (query) => (query.state.data?.emailVerificata === false ? 'always' : false),
  })
  const { data, isPending, isError } = richiesta

  // Il backend ha detto "non sei più dentro". La pagina resta com'è, con quello che si stava scrivendo,
  // e una finestra (componente Rientro) chiede di nuovo la password: { aperta } oppure null.
  const [scaduta, setScaduta] = useState(null)
  useEffect(() => {
    const finita = () => {
      const io = queryClient.getQueryData(CHIAVE)
      if (io?.registrazioneCompletata) setScaduta({ aperta: true })
      else if (io) queryClient.setQueryData(CHIAVE, null)
    }
    window.addEventListener(SESSIONE_FINITA, finita)
    return () => window.removeEventListener(SESSIONE_FINITA, finita)
  }, [queryClient])

  // Finché non si rientra, gli aggiornamenti da soli si fermano: arriverebbero le risposte per chi è fuori,
  // e i moduli aperti sparirebbero dalla pagina
  const fermo = scaduta !== null
  useEffect(() => {
    focusManager.setFocused(fermo ? false : undefined)
  }, [fermo])

  // Svuota la memoria delle risposte (niente dati dell'account di prima), ma NON le chiamate
  // "usa e getta" (meta.unaVolta): rifarle darebbe un errore.
  const dimenticaRisposte = () =>
    queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== 'io' && !q.meta?.unaVolta })

  function entrato(utente, { aggiungi }) {
    const rientro = scaduta !== null
    setScaduta(null)
    if (aggiungi) dimenticaRisposte()
    queryClient.setQueryData(CHIAVE, utente)
    if (rientro) queryClient.invalidateQueries({ predicate: (q) => q.queryKey[0] !== 'io' && !q.meta?.unaVolta })
  }

  const accedi = useMutation({
    mutationFn: ({ identificativo, password, aggiungi }) => api.accedi(identificativo, password, aggiungi),
    onSuccess: entrato,
  })

  // Dopo "Continua con Google" il backend risponde con i dati dell'account (anche se incompleto)
  const accediConGoogle = useMutation({
    mutationFn: ({ credenziale, aggiungi }) => api.accediConGoogle(credenziale, aggiungi),
    onSuccess: entrato,
  })

  // Da qui in poi si è fuori: niente dati privati rimasti in memoria
  function fuori() {
    setScaduta(null)
    queryClient.setQueryData(CHIAVE, null)
    dimenticaRisposte()
  }

  const esci = useMutation({
    mutationFn: api.esci,
    onSuccess: () => {
      cancellaTutteLeBozze()
      fuori()
    },
  })

  const valore = {
    utente: data ?? null,
    caricamento: isPending,
    // Il server non ha risposto a "chi sono?": non si sa se si è dentro, quindi non si mostra né l'una né l'altra cosa
    problema: isError && data === undefined ? richiesta : null,
    // L'accesso è scaduto mentre si usava il sito (vedi Rientro)
    rientroAperto: Boolean(scaduta?.aperta) && Boolean(data),
    rimandaRientro: () => setScaduta({ aperta: false }), // la finestra torna alla prossima cosa che richiede l'accesso
    continuaDaFuori: fuori,
    accedi: (identificativo, password, { aggiungi = false } = {}) =>
      accedi.mutateAsync({ identificativo, password, aggiungi }),
    // { credenziale, aggiungi }. Sempre la stessa funzione: il pulsante Google non si ridisegna
    accediConGoogle: accediConGoogle.mutateAsync,
    esci: () => esci.mutateAsync(), // esce da TUTTI gli account di questo browser
    // Cambio account: il sito si ricarica da zero, così non resta niente dell'account di prima
    cambiaAccount: async (id) => {
      await api.cambiaAccount(id)
      window.location.assign('/')
    },
    // Esce solo dall'account attivo: si passa al prossimo collegato (o si esce del tutto)
    esciDaQuesto: async () => {
      await api.esciDaQuesto()
      cancellaBozza(data?.id)
      window.location.assign('/')
    },
    // Dopo la verifica dell'email o un cambio di dati: richiede di nuovo "chi sono?"
    aggiorna: () => queryClient.invalidateQueries({ queryKey: CHIAVE }),
    // Dopo aver modificato il proprio profilo il backend rimanda i dati nuovi: li mettiamo subito al posto dei vecchi
    impostaUtente: (utente) => queryClient.setQueryData(CHIAVE, utente),
    // Dopo il cambio password le sessioni sono state chiuse dal backend
    dimentica: () => {
      setScaduta(null)
      queryClient.setQueryData(CHIAVE, null)
    },
  }

  return <AutenticazioneContext.Provider value={valore}>{children}</AutenticazioneContext.Provider>
}
