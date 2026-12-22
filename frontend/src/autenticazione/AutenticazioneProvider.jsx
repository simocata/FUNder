import { useEffect } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from '../api/auth.js'
import { SESSIONE_FINITA } from '../api/client.js'
import { AutenticazioneContext } from './contesto.js'

const CHIAVE = ['io']

// All'avvio del sito chiede al backend "chi sono?" e tiene la risposta per tutte le pagine.
export default function AutenticazioneProvider({ children }) {
  const queryClient = useQueryClient()

  const { data, isPending } = useQuery({
    queryKey: CHIAVE,
    queryFn: api.chiSono,
    staleTime: Infinity, // cambia solo quando facciamo login/logout o verifichiamo l'email
    retry: false,
  })

  // Il backend ha detto "non sei più dentro": l'intestazione e le pagine si aggiornano subito
  useEffect(() => {
    const finita = () => queryClient.setQueryData(CHIAVE, null)
    window.addEventListener(SESSIONE_FINITA, finita)
    return () => window.removeEventListener(SESSIONE_FINITA, finita)
  }, [queryClient])

  // Svuota la memoria delle risposte (niente dati dell'account di prima), ma NON le chiamate
  // "usa e getta" (meta.unaVolta): rifarle darebbe un errore.
  const dimenticaRisposte = () =>
    queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== 'io' && !q.meta?.unaVolta })

  const accedi = useMutation({
    mutationFn: ({ identificativo, password, aggiungi }) => api.accedi(identificativo, password, aggiungi),
    onSuccess: (utente, { aggiungi }) => {
      if (aggiungi) dimenticaRisposte()
      queryClient.setQueryData(CHIAVE, utente)
    },
  })

  // Dopo "Continua con Google" il backend risponde con i dati dell'account (anche se incompleto)
  const accediConGoogle = useMutation({
    mutationFn: ({ credenziale, aggiungi }) => api.accediConGoogle(credenziale, aggiungi),
    onSuccess: (utente, { aggiungi }) => {
      if (aggiungi) dimenticaRisposte()
      queryClient.setQueryData(CHIAVE, utente)
    },
  })

  const esci = useMutation({
    mutationFn: api.esci,
    onSuccess: () => {
      queryClient.setQueryData(CHIAVE, null)
      dimenticaRisposte() // niente dati privati rimasti dopo il logout
    },
  })

  const valore = {
    utente: data ?? null,
    caricamento: isPending,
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
      window.location.assign('/')
    },
    // Dopo la verifica dell'email o un cambio di dati: richiede di nuovo "chi sono?"
    aggiorna: () => queryClient.invalidateQueries({ queryKey: CHIAVE }),
    // Dopo aver modificato il proprio profilo il backend rimanda i dati nuovi: li mettiamo subito al posto dei vecchi
    impostaUtente: (utente) => queryClient.setQueryData(CHIAVE, utente),
    // Dopo il cambio password le sessioni sono state chiuse dal backend
    dimentica: () => queryClient.setQueryData(CHIAVE, null),
  }

  return <AutenticazioneContext.Provider value={valore}>{children}</AutenticazioneContext.Provider>
}
