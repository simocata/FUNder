import { useQuery } from '@tanstack/react-query'
import * as api from '../../api/eventi.js'
import { useAutenticazione } from '../../autenticazione/useAutenticazione.js'
import { formattaDataOra, formattaPrezzo } from '../../utilita/date.js'
import styles from './BarraPartecipa.module.css'

const RISPOSTE = { SI: 'Hai risposto: ci vado', FORSE: 'Hai risposto: forse', NO: 'Hai risposto: non posso' }

// Solo sul telefono: prezzo e pulsante sempre in basso, così si partecipa senza cercare.
// Chi ha già risposto vede la sua risposta. Le richieste sono le stesse di Iscrizione e CiVado: partono una volta sola.
export default function BarraPartecipa({ evento }) {
  const { utente } = useAutenticazione()
  const iscrizione = useQuery({
    queryKey: ['iscrizione', String(evento.id), utente?.username],
    queryFn: () => api.iscrizione(evento.id),
    enabled: evento.iscrizioniAperte,
  }).data
  const sondaggio = useQuery({
    queryKey: ['partecipazione', String(evento.id), utente?.username],
    queryFn: () => api.partecipazione(evento.id),
    enabled: evento.chiediPartecipazione,
  }).data

  const mia = iscrizione?.mia
  const pieno = iscrizione?.postiMassimi != null && iscrizione.occupati >= iscrizione.postiMassimi
  const fatto = evento.iscrizioniAperte ? mia && (mia.inAttesa ? 'Sei in lista d’attesa' : 'Sei iscritto') : RISPOSTE[sondaggio?.mia]
  const invito = !evento.iscrizioniAperte ? 'Ci vado' : pieno ? 'Lista d’attesa' : 'Iscriviti'

  return (
    <div className={styles.barra}>
      <div>
        <strong>{fatto || formattaPrezzo(evento.prezzo)}</strong>
        <span>{formattaDataOra(evento.inizio)}</span>
      </div>
      <a href={evento.iscrizioniAperte ? '#partecipa' : '#chi-viene'} className={fatto ? styles.cambia : styles.partecipa}>
        {fatto ? 'Cambia' : invito}
      </a>
    </div>
  )
}
