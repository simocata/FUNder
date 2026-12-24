import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/profili.js'

// I voti agli eventi di un profilo (li usano l'intestazione e la sezione in fondo: una sola richiesta).
export function useVotiProfilo(username) {
  return useQuery({ queryKey: ['recensioni-profilo', username], queryFn: () => api.recensioniProfilo(username) })
}
