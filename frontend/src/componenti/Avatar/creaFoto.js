// Trasforma un omino o le iniziali in un file immagine, da caricare come una normale foto profilo.
const LATO = 400

async function file(disegna) {
  const tela = document.createElement('canvas')
  tela.width = tela.height = LATO
  await disegna(tela.getContext('2d'))
  const dati = await new Promise((ok) => tela.toBlob(ok, 'image/png'))
  return new File([dati], 'avatar.png', { type: 'image/png' })
}

export const fotoDaOmino = (indirizzo) =>
  file(async (penna) => {
    const immagine = new Image()
    immagine.src = indirizzo
    await immagine.decode()
    penna.drawImage(immagine, 0, 0, LATO, LATO)
  })

export const fotoDaIniziali = (iniziali) =>
  file(async (penna) => {
    const carattere = `800 ${iniziali.length > 1 ? 160 : 200}px 'Unbounded Variable', system-ui, sans-serif`
    await document.fonts.load(carattere, iniziali)
    penna.fillStyle = '#ff4d6d'
    penna.fillRect(0, 0, LATO, LATO)
    penna.fillStyle = '#1a0510'
    penna.font = carattere
    penna.textAlign = 'center'
    penna.textBaseline = 'middle'
    penna.fillText(iniziali, LATO / 2, LATO / 2 + 8)
  })
