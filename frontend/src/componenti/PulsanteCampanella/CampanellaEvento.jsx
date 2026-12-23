import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from '../../api/eventi.js'
import { mostraMessaggio } from '../../utilita/messaggi.js'
import PulsanteCampanella from './PulsanteCampanella.jsx'
import styles from './PulsanteCampanella.module.css'

// "Avvisami se cambia" sulla pagina dell'evento. Si accende da sola con il cuore o "Ci vado"/"Forse",
// ma si può spegnere. Chi è iscritto riceve comunque gli avvisi sui cambiamenti.
export default function CampanellaEvento({ idEvento }) {
  const client = useQueryClient()
  const chiave = ['campanella-evento', String(idEvento)]
  const { data } = useQuery({ queryKey: chiave, queryFn: () => api.campanellaEvento(idEvento) })
  const cambia = useMutation({
    mutationFn: (accesa) => (accesa ? api.accendiCampanellaEvento(idEvento) : api.spegniCampanellaEvento(idEvento)),
    onSuccess: (stato) => {
      client.setQueryData(chiave, stato)
      mostraMessaggio(stato.attiva ? 'Ti avviseremo se l’evento cambia' : 'Niente più avvisi su questo evento')
    },
    onError: () => mostraMessaggio('Non sono riuscito a cambiarla: riprova'),
  })
  if (!data) return null
  return (
    <div className={styles.riga}>
      <PulsanteCampanella
        accesa={data.attiva}
        onCambia={(accesa) => cambia.mutate(accesa)}
        occupato={cambia.isPending}
        testoAcceso="Ti avvisiamo se cambia"
        testoSpento="Avvisami se cambia"
        titolo="Un avviso se cambiano data, ora o luogo, o se viene cancellato"
      />
      {data.iscritto && !data.attiva && <p className={styles.nota}>Sei iscritto: i cambiamenti te li diciamo comunque.</p>}
    </div>
  )
}
