import { Navigate, Outlet, useLocation } from 'react-router'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'

// Mette un "cancello" davanti alle pagine per chi è loggato: i visitatori vanno al login
// (e dopo il login tornano qui).
export default function RichiedeAccesso() {
  const { utente, caricamento } = useAutenticazione()
  const posizione = useLocation()
  if (caricamento) return null
  if (!utente) return <Navigate to="/accedi" replace state={{ da: posizione.pathname }} />
  return <Outlet />
}
