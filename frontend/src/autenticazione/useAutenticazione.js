import { useContext } from 'react'
import { AutenticazioneContext } from './contesto.js'

// Da usare in qualsiasi componente: const { utente } = useAutenticazione()
export function useAutenticazione() {
  const valore = useContext(AutenticazioneContext)
  if (!valore) throw new Error('useAutenticazione va usato dentro AutenticazioneProvider')
  return valore
}
