import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, RouterProvider } from 'react-router'
import './index.css'
import Home from './pagine/Home/Home.jsx'
import NonTrovata from './pagine/NonTrovata/NonTrovata.jsx'

// L'elenco delle pagine del sito: "a questo indirizzo mostra questa pagina".
// Le altre pagine (eventi, profilo, accedi, ...) si aggiungono qui man mano.
const router = createBrowserRouter([
  { path: '/', element: <Home /> },
  { path: '*', element: <NonTrovata /> }, // qualsiasi altro indirizzo
])

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <RouterProvider router={router} />
  </StrictMode>,
)
