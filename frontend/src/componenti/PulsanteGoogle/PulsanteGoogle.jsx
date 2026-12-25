import { useEffect, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import styles from './PulsanteGoogle.module.css'

const SCRIPT = 'https://accounts.google.com/gsi/client'
let caricamento = null

// Scarica lo script di Google una sola volta
function caricaScript() {
  caricamento ??= new Promise((resolve, reject) => {
    const s = document.createElement('script')
    s.src = SCRIPT
    s.async = true
    s.onload = resolve
    s.onerror = () => {
      caricamento = null
      reject(new Error('Non riesco a caricare Google'))
    }
    document.head.appendChild(s)
  })
  return caricamento
}

// "Continua con Google". Non si vede se il backend non ha l'ID cliente di Google (vedi docs/GOOGLE.md).
// aggiungi: da «Aggiungi un account» (il sito poi si ricarica con il nuovo account)
// resta: dopo l'accesso non si cambia pagina (vedi Rientro)
export default function PulsanteGoogle({ dopo = '/', aggiungi = false, resta = false }) {
  const { accediConGoogle } = useAutenticazione()
  const navigate = useNavigate()
  const contenitore = useRef(null)
  const [errore, setErrore] = useState(null)
  const { data } = useQuery({ queryKey: ['configGoogle'], queryFn: api.configGoogle, staleTime: Infinity, retry: false })
  const clientId = data?.clientId

  useEffect(() => {
    if (!clientId) return undefined
    let annullato = false
    caricaScript()
      .then(() => {
        if (annullato || !contenitore.current) return
        window.google.accounts.id.initialize({
          client_id: clientId,
          callback: async ({ credential }) => {
            setErrore(null)
            try {
              await accediConGoogle({ credenziale: credential, aggiungi })
              if (aggiungi) window.location.assign(dopo)
              else if (!resta) navigate(dopo, { replace: true })
            } catch (e) {
              setErrore(e.message)
            }
          },
        })
        window.google.accounts.id.renderButton(contenitore.current, {
          theme: 'outline',
          size: 'large',
          text: 'continue_with',
          locale: 'it',
          width: 280,
        })
      })
      .catch((e) => !annullato && setErrore(e.message))
    return () => {
      annullato = true
    }
  }, [clientId, accediConGoogle, navigate, dopo, aggiungi, resta])

  if (!clientId) return null
  return (
    <div className={styles.contenitore}>
      <p className={styles.oppure}>oppure</p>
      <div ref={contenitore} />
      {errore && (
        <p role="alert" className={styles.errore}>
          {errore}
        </p>
      )}
    </div>
  )
}
