import { Navigate, Outlet } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { useRitorno } from '../../utilita/useRitorno.js'

// Mette un "cancello" davanti alle pagine per chi è loggato: i visitatori vanno al login
// (e dopo il login tornano qui).
export default function RichiedeAccesso() {
  const { utente, caricamento, problema } = useAutenticazione()
  const ritorno = useRitorno()
  if (caricamento || problema) return null // se il server non risponde lo dice il Layout, con «Riprova»
  if (!utente) return <Navigate to="/accedi" replace state={ritorno} />
  return <Outlet />
}
