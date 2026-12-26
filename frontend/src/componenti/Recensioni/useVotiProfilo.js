import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/profili.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'

// I voti agli eventi di un profilo (li usano l'intestazione e la sezione in fondo: una sola richiesta).
// La risposta dice anche quali può togliere chi guarda: per questo la chiave comprende chi è.
export function useVotiProfilo(username) {
  const { utente } = useAutenticazione()
  return useQuery({
    queryKey: ['recensioni-profilo', username, utente?.username ?? null],
    queryFn: () => api.recensioniProfilo(username),
  })
}
