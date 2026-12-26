import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import * as api from '../../api/auth.js'
import Campo from '../../componenti/Campo/Campo.jsx'
import Pulsante from '../../componenti/Pulsante/Pulsante.jsx'
import styles from '../../componenti/Modulo/Modulo.module.css'
import stili from './Impostazioni.module.css'

// Come si entra: email e password. Per cambiarle serve la password di adesso.
export default function Accesso({ utente }) {
  return (
    <section aria-labelledby="titolo-accesso">
      <h2 id="titolo-accesso">Email e password</h2>
      <p>
        Entri con <strong className={stili.indirizzo}>{utente.email}</strong>
        {!utente.emailVerificata && ' (non ancora confermata)'}
      </p>
      {utente.haPassword ? (
        <>
          <CambiaEmail />
          <CambiaPassword />
        </>
      ) : (
        <SoloGoogle utente={utente} />
      )}
    </section>
  )
}

function CambiaEmail() {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const invio = useMutation({
    mutationFn: () => api.cambiaEmail(email.trim(), password),
    onSuccess: () => setPassword(''),
  })
  const erroreDi = (campo) => (invio.error?.campo === campo ? invio.error.message : undefined)

  return (
    <details className={stili.cambio}>
      <summary>Cambia email</summary>
      {invio.isSuccess ? (
        <p role="status" className={styles.successo}>
          Ti abbiamo scritto a <strong className={stili.indirizzo}>{email.trim()}</strong>: apri il link entro un’ora per confermare. Fino ad
          allora resta valida l’email di adesso.
        </p>
      ) : (
        <form
          className={styles.modulo}
          onSubmit={(e) => {
            e.preventDefault()
            invio.mutate()
          }}
        >
          {invio.error && !invio.error.campo && (
            <p role="alert" className={styles.erroreGenerale}>
              {invio.error.message}
            </p>
          )}
          <Campo
            etichetta="Nuova email"
            tipo="email"
            valore={email}
            onChange={setEmail}
            errore={erroreDi('nuovaEmail')}
            aiuto="Ti mandiamo lì un link per confermarla."
            autoComplete="email"
            maxLength={254}
            required
          />
          <Campo
            etichetta="Password di adesso"
            tipo="password"
            valore={password}
            onChange={setPassword}
            errore={erroreDi('passwordAttuale')}
            autoComplete="current-password"
            required
          />
          <Pulsante type="submit" disabled={invio.isPending}>
            {invio.isPending ? 'Invio…' : 'Mandami il link'}
          </Pulsante>
        </form>
      )}
    </details>
  )
}

function CambiaPassword() {
  const [attuale, setAttuale] = useState('')
  const [nuova, setNuova] = useState('')
  const invio = useMutation({
    mutationFn: () => api.cambiaPassword(attuale, nuova),
    onSuccess: () => {
      setAttuale('')
      setNuova('')
    },
  })
  const erroreDi = (...campi) => (campi.includes(invio.error?.campo) ? invio.error.message : undefined)

  return (
    <details className={stili.cambio}>
      <summary>Cambia password</summary>
      <form
        className={styles.modulo}
        onSubmit={(e) => {
          e.preventDefault()
          invio.mutate()
        }}
      >
        {invio.error && !invio.error.campo && (
          <p role="alert" className={styles.erroreGenerale}>
            {invio.error.message}
          </p>
        )}
        <Campo
          etichetta="Password di adesso"
          tipo="password"
          valore={attuale}
          onChange={setAttuale}
          errore={erroreDi('passwordAttuale')}
          autoComplete="current-password"
          required
        />
        <Campo
          etichetta="Nuova password"
          tipo="password"
          valore={nuova}
          onChange={setNuova}
          errore={erroreDi('nuovaPassword', 'password')}
          aiuto="Almeno 8 caratteri, non troppo facile da indovinare."
          autoComplete="new-password"
          minLength={8}
          required
        />
        <Pulsante type="submit" disabled={invio.isPending}>
          {invio.isPending ? 'Salvo…' : 'Cambia password'}
        </Pulsante>
        {invio.isSuccess && (
          <p role="status" className={styles.successo}>
            Password cambiata. Gli altri dispositivi sono stati disconnessi; qui resti dentro.
          </p>
        )}
      </form>
    </details>
  )
}

// Chi entra con Google non ha una password: se la vuole, la sceglie dal link di «Password dimenticata»
function SoloGoogle({ utente }) {
  const invio = useMutation({ mutationFn: () => api.passwordDimenticata(utente.email) })
  return (
    <>
      <p className={stili.tenue}>
        Entri con Google, quindi qui non hai una password. Se ne scegli una potrai entrare anche con quella, e cambiare email.
      </p>
      {invio.isSuccess ? (
        <p role="status" className={styles.successo}>
          Ti abbiamo scritto: apri il link entro un’ora per scegliere la password. Poi dovrai rientrare.
        </p>
      ) : (
        <Pulsante type="button" variante="secondario" disabled={invio.isPending} onClick={() => invio.mutate()}>
          {invio.isPending ? 'Invio…' : 'Scegli una password'}
        </Pulsante>
      )}
      {invio.isError && (
        <p role="alert" className={styles.erroreGenerale}>
          {invio.error.message}
        </p>
      )}
    </>
  )
}
