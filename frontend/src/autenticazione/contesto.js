import { createContext } from 'react'

// Il "chi sono?" condiviso da tutte le pagine: { utente, caricamento, problema, accedi, esci, ... }
export const AutenticazioneContext = createContext(null)
