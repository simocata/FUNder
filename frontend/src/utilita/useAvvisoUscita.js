import { useEffect } from 'react'
import { useBlocker } from 'react-router'

// Prima di lasciare la pagina con modifiche non salvate, chiede conferma.
// Vale per i link del sito, per il tasto Indietro e per chiudere o ricaricare la scheda del browser.
// daChiedere: una funzione che dice se in questo momento c'è qualcosa da perdere.
export function useAvvisoUscita(daChiedere, messaggio) {
  const blocco = useBlocker(({ currentLocation, nextLocation }) => currentLocation.pathname !== nextLocation.pathname && daChiedere())

  useEffect(() => {
    if (blocco.state !== 'blocked') return
    if (window.confirm(messaggio)) blocco.proceed()
    else blocco.reset()
  }, [blocco, messaggio])

  useEffect(() => {
    const chiude = (evento) => {
      if (daChiedere()) evento.preventDefault() // il browser mostra la sua domanda
    }
    window.addEventListener('beforeunload', chiude)
    return () => window.removeEventListener('beforeunload', chiude)
  }, [daChiedere])
}
