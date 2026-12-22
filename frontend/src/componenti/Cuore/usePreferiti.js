import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'

// Quali eventi hanno il mio cuore, e come metterlo o toglierlo. Chi non è collegato viene mandato ad accedere.
export function usePreferiti() {
  const { utente } = useAutenticazione()
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const { data: ids = [] } = useQuery({
    queryKey: ['preferiti', 'id', utente?.username],
    queryFn: api.idPreferiti,
    enabled: Boolean(utente),
  })

  const cambia = useMutation({
    mutationFn: ({ id, metti }) => (metti ? api.mettiCuore(id) : api.togliCuore(id)),
    // I numeri sotto le carte vanno riletti
    onSuccess: (_, { metti }) => {
      mostraMessaggio(metti ? 'Salvato nei preferiti' : 'Tolto dai preferiti')
      return queryClient.invalidateQueries()
    },
    onError: () => mostraMessaggio('Non sono riuscito a salvarlo: riprova'),
  })

  return {
    haCuore: (id) => ids.includes(id),
    alterna: (id) => (utente ? cambia.mutate({ id, metti: !ids.includes(id) }) : navigate('/accedi')),
    occupato: cambia.isPending,
  }
}
