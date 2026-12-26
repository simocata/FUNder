const vuoto = (testo) => String(testo ?? '').trim() === ''

// Controlla tutto il modulo in una volta, prima di mandarlo: { campo: messaggio }, vuoto se va bene.
// Le regole vere restano nel backend (EventoRequest): qui servono a dire tutto subito, invece di un errore alla volta.
export function controllaEvento(dati, { inizioDiPrima = null, quanteFoto, adesso = new Date() }) {
  const errori = {}
  const manca = (campo, messaggio) => {
    if (vuoto(dati[campo])) errori[campo] = messaggio
  }
  manca('titolo', 'Scrivi il titolo')
  manca('inizio', 'Scegli quando inizia')
  manca('luogo', 'Scrivi il nome del luogo')
  manca('indirizzo', "Scrivi l'indirizzo")
  manca('prezzo', 'Scrivi il prezzo (0 se è gratis)')

  // Modificando un evento già iniziato la data può restare com'è
  if (!errori.inizio && dati.inizio !== inizioDiPrima && new Date(dati.inizio) < adesso) {
    errori.inizio = 'La data non può essere nel passato'
  }
  if (dati.fine && dati.inizio && new Date(dati.fine) < new Date(dati.inizio)) {
    errori.fine = "La fine non può essere prima dell'inizio"
  }
  if (vuoto(dati.latitudine) || vuoto(dati.longitudine)) {
    errori.latitudine = 'Scegli il luogo sulla mappa: premi «Trova sulla mappa» o tocca la mappa'
  }
  if (!errori.prezzo && Number(dati.prezzo) < 0) errori.prezzo = 'Il prezzo non può essere negativo'
  if (dati.partecipazione === 'iscrizione' && !vuoto(dati.postiMassimi) && Number(dati.postiMassimi) < 1) {
    errori.postiMassimi = 'I posti devono essere almeno 1'
  }
  if (!vuoto(dati.linkEsterno) && !/^https?:\/\/\S+$/i.test(dati.linkEsterno.trim())) {
    errori.linkEsterno = 'Il link deve iniziare con http:// o https://'
  }
  if (quanteFoto === 0) errori.foto = 'Aggiungi almeno una foto'
  if (dati.categorie.length === 0) errori.categorie = 'Scegli almeno una categoria'
  return errori
}
