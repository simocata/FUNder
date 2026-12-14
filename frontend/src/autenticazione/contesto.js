import { createContext } from 'react'

// Il "chi sono?" condiviso da tutte le pagine: { utente, caricamento, accedi, esci }
export const AutenticazioneContext = createContext(null)
