import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'

// Evento → persone che seguo e ci vanno. Una sola richiesta per tutte le schede della pagina.
export function useSeguitiCiVanno() {
  const { utente } = useAutenticazione()
  const { data } = useQuery({
    queryKey: ['seguiti-ci-vanno', utente?.username],
    queryFn: api.seguitiCiVanno,
    enabled: Boolean(utente),
    staleTime: 60_000,
  })
  return (idEvento) => data?.[idEvento] ?? []
}

function nome(p) {
  return p.nome || `@${p.username}`
}

// "Marta ci va", "Marta e Luca ci vanno", "Marta e altri 2 ci vanno"; a evento finito "Marta c'era"…
export function frase(persone, totale = persone.length, finito = false) {
  const [uno, tanti] = finito ? ["c'era", "c'erano"] : ['ci va', 'ci vanno']
  if (totale === 0) return ''
  if (totale === 1) return `${nome(persone[0])} ${uno}`
  if (totale === 2 && persone.length >= 2) return `${nome(persone[0])} e ${nome(persone[1])} ${tanti}`
  return `${nome(persone[0])} e altri ${totale - 1} che segui ${tanti}`
}
