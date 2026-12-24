import { Navigate, Outlet } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { useRitorno } from '../../utilita/useRitorno.js'

// Mette un "cancello" davanti alle pagine per chi è loggato: i visitatori vanno al login
// (e dopo il login tornano qui).
export default function RichiedeAccesso() {
  const { utente, caricamento } = useAutenticazione()
  const ritorno = useRitorno()
  if (caricamento) return null
  if (!utente) return <Navigate to="/accedi" replace state={ritorno} />
  return <Outlet />
}
