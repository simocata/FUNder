import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createBrowserRouter, RouterProvider } from 'react-router'
import './index.css'
import AutenticazioneProvider from './autenticazione/AutenticazioneProvider.jsx'
import Layout from './componenti/Layout/Layout.jsx'
import Accedi from './pagine/Accedi/Accedi.jsx'
import Home from './pagine/Home/Home.jsx'
import NonTrovata from './pagine/NonTrovata/NonTrovata.jsx'
import PasswordDimenticata from './pagine/PasswordDimenticata/PasswordDimenticata.jsx'
import Privacy from './pagine/Privacy/Privacy.jsx'
import Registrati from './pagine/Registrati/Registrati.jsx'
import ReimpostaPassword from './pagine/ReimpostaPassword/ReimpostaPassword.jsx'
import Termini from './pagine/Termini/Termini.jsx'
import VerificaEmail from './pagine/VerificaEmail/VerificaEmail.jsx'

// L'elenco delle pagine del sito: "a questo indirizzo mostra questa pagina".
// Tutte stanno dentro il Layout (intestazione + piede). Le altre pagine
// (eventi, profilo, impostazioni, ...) si aggiungono qui man mano.
const router = createBrowserRouter([
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Home /> },
      { path: '/accedi', element: <Accedi /> },
      { path: '/registrati', element: <Registrati /> },
      { path: '/verifica-email', element: <VerificaEmail /> },
      { path: '/password-dimenticata', element: <PasswordDimenticata /> },
      { path: '/reimposta-password', element: <ReimpostaPassword /> },
      { path: '/privacy', element: <Privacy /> },
      { path: '/termini', element: <Termini /> },
      { path: '*', element: <NonTrovata /> }, // qualsiasi altro indirizzo
    ],
  },
])

// TanStack Query: si occupa di caricamento, errori e memoria delle risposte
const queryClient = new QueryClient()

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <AutenticazioneProvider>
        <RouterProvider router={router} />
      </AutenticazioneProvider>
    </QueryClientProvider>
  </StrictMode>,
)
