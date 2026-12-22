import { useEffect } from 'react'

// Il titolo della scheda del browser (e della cronologia, dei preferiti, delle condivisioni):
// "Jazz sui Navigli · FUNder". Senza titolo resta "FUNder".
export function useTitolo(titolo) {
  useEffect(() => {
    document.title = titolo ? `${titolo} · FUNder` : 'FUNder'
    return () => {
      document.title = 'FUNder'
    }
  }, [titolo])
}
