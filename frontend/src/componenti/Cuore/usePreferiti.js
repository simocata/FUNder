import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import { useRitorno } from '../../utilita/useRitorno.js'

// Quali eventi hanno il mio cuore, e come metterlo o toglierlo. Chi non è collegato viene mandato ad accedere.
export function usePreferiti() {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const ritorno = useRitorno()
  const queryClient = useQueryClient()

  const { data: ids = [] } = useQuery({
    queryKey: ['preferiti', 'id', utente?.username],
    queryFn: api.idPreferiti,
    enabled: Boolean(utente),
  })

  const cambia = useMutation({
    mutationFn: ({ id, metti }) => (metti ? api.mettiCuore(id) : api.togliCuore(id)),
    // I numeri sotto le carte vanno riletti. "Per te" invece no: l'evento salvato resta al suo posto
    // con il cuore pieno, e sparisce solo ricaricando la pagina (sparire subito sembrava un errore).
    onSuccess: (_, { metti }) => {
      if (metti) mostraMessaggio('Salvato nei preferiti', { testo: 'Vedi', a: '/preferiti' })
      else mostraMessaggio('Tolto dai preferiti')
      return queryClient.invalidateQueries({ predicate: (q) => !(q.queryKey[0] === 'eventi' && q.queryKey[1] === 'per-te') })
    },
    onError: () => mostraMessaggio('Non sono riuscito a salvarlo: riprova'),
  })

  return {
    haCuore: (id) => ids.includes(id),
    alterna: (id) => (utente ? cambia.mutate({ id, metti: !ids.includes(id) }) : navigate('/accedi', { state: ritorno })),
    occupato: cambia.isPending,
  }
}
