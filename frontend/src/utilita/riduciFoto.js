// Le foto dei telefoni pesano spesso più di 5 MB e hanno anche 50 o 200 milioni di pixel: il server non le prende.
// Qui le rimpiccioliamo nel browser prima di inviarle: vanno sempre bene, partono prima e consumano meno dati.
// (Il server le ridisegna comunque, larghe al massimo 1600 px: qui si resta un po' sopra per non perdere qualità.)

const TIPI = ['image/jpeg', 'image/png', 'image/webp']
const QUALITA = 0.9

// Si apre con <img>: il browser raddrizza da solo le foto "sdraiate" e apre quelle enormi già in piccolo
async function rimpicciolisci(file, lato, maxByte) {
  const indirizzo = URL.createObjectURL(file)
  try {
    const immagine = new Image()
    await new Promise((aperta, illeggibile) => {
      immagine.onload = aperta
      immagine.onerror = () => illeggibile(new Error('illeggibile'))
      immagine.src = indirizzo
    })
    const lungo = Math.max(immagine.naturalWidth, immagine.naturalHeight)
    if (lungo <= lato && file.size <= maxByte) return file // va già bene così com'è

    const scala = Math.min(1, lato / lungo)
    const tela = document.createElement('canvas')
    tela.width = Math.max(1, Math.round(immagine.naturalWidth * scala))
    tela.height = Math.max(1, Math.round(immagine.naturalHeight * scala))
    const penna = tela.getContext('2d')
    penna.imageSmoothingQuality = 'high'
    penna.fillStyle = '#fff' // le parti trasparenti diventano bianche, come fa il server
    penna.fillRect(0, 0, tela.width, tela.height)
    penna.drawImage(immagine, 0, 0, tela.width, tela.height)
    const dati = await new Promise((fatto) => tela.toBlob(fatto, 'image/jpeg', QUALITA))
    tela.width = tela.height = 0 // Safari libera la memoria solo così
    return new File([dati], `${file.name.replace(/\.[^.]*$/, '')}.jpg`, { type: 'image/jpeg' })
  } finally {
    URL.revokeObjectURL(indirizzo)
  }
}

/**
 * La foto pronta da inviare: la stessa se va già bene, altrimenti con il lato lungo di "lato" pixel, in JPEG.
 * Se non si può usare lancia un errore con un messaggio da mostrare.
 */
export async function riduciFoto(file, lato, maxByte) {
  if (!TIPI.includes(file.type)) throw new Error('Puoi usare solo foto JPEG, PNG o WebP.')
  // Se il browser non riesce ad aprirla resta l'originale: se il peso va bene, a controllarla ci pensa il server
  const pronta = await rimpicciolisci(file, lato, maxByte).catch(() => file)
  if (pronta.size > maxByte) throw new Error('Non riesco ad aprire questa foto per rimpicciolirla: prova con un’altra.')
  return pronta
}
