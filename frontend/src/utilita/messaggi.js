// I messaggi brevi in basso ("Salvato nei preferiti", "Link copiato"): chiunque può chiamare
// mostraMessaggio(testo); li disegna il componente Messaggi, che sta nel Layout.
export const EVENTO_MESSAGGIO = 'funder:messaggio'

// link (facoltativo): { testo: 'Vedi', a: '/preferiti' } aggiunge un collegamento al messaggio
export function mostraMessaggio(testo, link = null) {
  window.dispatchEvent(new CustomEvent(EVENTO_MESSAGGIO, { detail: { testo, link } }))
}

// Copia un testo e lo dice; se il browser non lo permette, lo dice lo stesso (con il link da copiare a mano)
export async function copia(testo, conferma = 'Link copiato') {
  try {
    await navigator.clipboard.writeText(testo)
    mostraMessaggio(conferma)
  } catch {
    mostraMessaggio('Non riesco a copiare: tieni premuto sul link per copiarlo')
  }
}
