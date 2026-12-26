import { useMutation } from '@tanstack/react-query'
import * as api from '../../api/auth.js'

// Pulsante «Rimandami l’email» per chi non ha ancora confermato l'indirizzo, con la risposta accanto.
// Lo stile del pulsante lo decide il riquadro che lo contiene.
export default function RimandaConferma() {
  const invio = useMutation({ mutationFn: api.reinviaVerifica })
  return (
    <>
      <button type="button" onClick={() => invio.mutate()} disabled={invio.isPending}>
        Rimandami l’email
      </button>
      {invio.isSuccess && <span> Fatto: ti abbiamo scritto un nuovo link.</span>}
      {invio.isError && <span> {invio.error.message || 'Non riusciamo a inviarla ora, riprova più tardi.'}</span>}
    </>
  )
}
