import { useLocation } from 'react-router'

const PAGINE_DI_ACCESSO = ['/accedi', '/registrati', '/password-dimenticata', '/reimposta-password', '/verifica-email', '/completa-registrazione']

// Dove tornare dopo l'accesso: la pagina di adesso (con filtri e punto della pagina).
// Si passa così: <Link to="/accedi" state={ritorno}>. Tra le pagine di accesso resta quella da cui si era partiti.
export function useRitorno() {
  const { pathname, search, hash, state } = useLocation()
  if (PAGINE_DI_ACCESSO.includes(pathname)) return state?.da ? { da: state.da } : null
  return { da: pathname + search + hash }
}
