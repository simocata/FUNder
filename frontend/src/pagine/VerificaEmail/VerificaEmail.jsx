import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import * as api from '../../api/auth.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import styles from '../../componenti/Modulo/Modulo.module.css'
import { useTitolo } from '../../utilita/useTitolo.js'

// La pagina del link ricevuto per email: /verifica-email?token=... (con cambio=1 è il nuovo indirizzo scelto nelle impostazioni)
export default function VerificaEmail() {
  useTitolo('Conferma email')
  const [parametri] = useSearchParams()
  const token = parametri.get('token')
  const cambio = parametri.get('cambio') === '1'
  const { aggiorna } = useAutenticazione()

  // useQuery (e non un useEffect con fetch): il link si può usare UNA sola volta,
  // e in sviluppo React monta i componenti due volte. Con la stessa chiave la chiamata è una sola.
  const verifica = useQuery({
    queryKey: ['verifica-email', token],
    queryFn: () => (cambio ? api.confermaCambioEmail(token) : api.verificaEmail(token)),
    enabled: Boolean(token),
    retry: false,
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    meta: { unaVolta: true }, // il link vale una sola volta: la chiamata non va mai rifatta
  })

  useEffect(() => {
    if (verifica.isSuccess) aggiorna()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [verifica.isSuccess])

  let contenuto
  if (!token) {
    contenuto = <p className={styles.erroreGenerale}>Il link non è completo. Riapri il link dell&apos;email.</p>
  } else if (verifica.isPending) {
    contenuto = <p>Sto confermando la tua email…</p>
  } else if (verifica.isError) {
    contenuto = (
      <p role="alert" className={styles.erroreGenerale}>
        {verifica.error.message}
      </p>
    )
  } else {
    contenuto = (
      <p className={styles.successo}>
        {cambio
          ? 'Fatto! Da ora il tuo account usa questo indirizzo: lo usi per entrare e qui ti arrivano gli avvisi.'
          : 'Email confermata! Ora puoi pubblicare eventi, partecipare e commentare.'}
      </p>
    )
  }

  return (
    <main className={styles.pagina}>
      <h1>Conferma email</h1>
      {contenuto}
      <p className={styles.link}>
        <Link to="/">Vai alla home</Link>
      </p>
    </main>
  )
}
