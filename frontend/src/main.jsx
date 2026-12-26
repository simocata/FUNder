import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router'
import '@fontsource-variable/figtree'
import '@fontsource-variable/unbounded'
import './index.css'
import AutenticazioneProvider from './autenticazione/AutenticazioneProvider.jsx'
import Layout from './componenti/Layout/Layout.jsx'
import RichiedeAccesso from './componenti/RichiedeAccesso/RichiedeAccesso.jsx'
import Accedi from './pagine/Accedi/Accedi.jsx'
import ErrorePagina from './pagine/ErrorePagina/ErrorePagina.jsx'
import DettaglioEvento from './pagine/DettaglioEvento/DettaglioEvento.jsx'
import Home from './pagine/Home/Home.jsx'
import IMieiEventi from './pagine/IMieiEventi/IMieiEventi.jsx'
import Admin from './pagine/Admin/Admin.jsx'
import Assistenza from './pagine/Assistenza/Assistenza.jsx'
import CompletaRegistrazione from './pagine/CompletaRegistrazione/CompletaRegistrazione.jsx'
import Impostazioni from './pagine/Impostazioni/Impostazioni.jsx'
import ModuloEvento from './pagine/ModuloEvento/ModuloEvento.jsx'
import NonTrovata from './pagine/NonTrovata/NonTrovata.jsx'
import PasswordDimenticata from './pagine/PasswordDimenticata/PasswordDimenticata.jsx'
import Profilo from './pagine/Profilo/Profilo.jsx'
import Preferiti from './pagine/Preferiti/Preferiti.jsx'
import Privacy from './pagine/Privacy/Privacy.jsx'
import Sezione from './pagine/Sezione/Sezione.jsx'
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
    errorElement: <ErrorePagina />, // se si rompe anche l'intestazione
    children: [
      {
        // Se una pagina va in errore, il messaggio compare dentro il Layout (intestazione e piede restano)
        errorElement: <ErrorePagina />,
        children: [
          { path: '/', element: <Home /> },
          { path: '/eventi/:id', element: <DettaglioEvento /> },
          { path: '/sezione/:nome', element: <Sezione /> },
          { path: '/accedi', element: <Accedi /> },
          { path: '/registrati', element: <Registrati /> },
          { path: '/verifica-email', element: <VerificaEmail /> },
          { path: '/password-dimenticata', element: <PasswordDimenticata /> },
          { path: '/reimposta-password', element: <ReimpostaPassword /> },
          { path: '/assistenza', element: <Assistenza /> },
          { path: '/privacy', element: <Privacy /> },
          { path: '/termini', element: <Termini /> },
          // Pagine per chi è loggato (i visitatori vengono mandati al login)
          {
            element: <RichiedeAccesso />,
            children: [
              { path: '/eventi/nuovo', element: <ModuloEvento /> },
              { path: '/eventi/:id/modifica', element: <ModuloEvento /> },
              { path: '/i-miei-eventi', element: <IMieiEventi /> },
              { path: '/preferiti', element: <Preferiti /> },
              { path: '/statistiche', element: <Navigate to="/i-miei-eventi" replace /> },
              { path: '/impostazioni', element: <Impostazioni /> },
              { path: '/admin', element: <Admin /> },
            ],
          },
          { path: '/completa-registrazione', element: <CompletaRegistrazione /> },
          { path: '/:handle', element: <Profilo /> }, // /@username (gli indirizzi senza @ finiscono in NonTrovata)
          { path: '*', element: <NonTrovata /> }, // qualsiasi altro indirizzo
        ],
      },
    ],
  },
])

// TanStack Query: si occupa di caricamento, errori e memoria delle risposte.
// Se una richiesta va male riprova da solo un paio di volte, ma solo quando può servire: non se il server ha detto di no
// (errori 4xx) e non dopo una lunga attesa andata a vuoto. Così il messaggio con «Riprova» arriva subito.
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (tentativi, errore) =>
        tentativi < 2 && errore.codice !== 'TEMPO_SCADUTO' && !(errore.stato >= 400 && errore.stato < 500),
    },
  },
})

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <AutenticazioneProvider>
        <RouterProvider router={router} />
      </AutenticazioneProvider>
    </QueryClientProvider>
  </StrictMode>,
)
