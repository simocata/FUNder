import { useEffect, useState } from 'react'

// Restituisce il valore con un po' di ritardo: serve a non chiamare il backend
// a ogni lettera mentre la persona scrive (es. controllo dello username).
export function useRitardo(valore, millisecondi = 400) {
  const [ritardato, setRitardato] = useState(valore)
  useEffect(() => {
    const timer = setTimeout(() => setRitardato(valore), millisecondi)
    return () => clearTimeout(timer)
  }, [valore, millisecondi])
  return ritardato
}
