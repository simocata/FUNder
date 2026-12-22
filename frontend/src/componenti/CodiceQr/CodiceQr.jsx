import { useEffect, useState } from 'react'
import QRCode from 'qrcode'
import Finestra from '../Finestra/Finestra.jsx'
import styles from './CodiceQr.module.css'

// Il codice QR di un link (evento o profilo): da mostrare dal telefono o da stampare su un volantino.
export default function CodiceQr({ link, nomeFile, etichetta = 'Codice QR', classe = '' }) {
  const [aperta, setAperta] = useState(false)
  const [immagine, setImmagine] = useState(null)

  useEffect(() => {
    if (!aperta) return
    let attivo = true
    QRCode.toDataURL(link, { width: 640, margin: 2, errorCorrectionLevel: 'M' })
      .then((url) => attivo && setImmagine(url))
      .catch(() => attivo && setImmagine(null))
    return () => {
      attivo = false
    }
  }, [aperta, link])

  return (
    <>
      <button type="button" className={classe || styles.pulsante} onClick={() => setAperta(true)}>
        {etichetta}
      </button>
      <Finestra aperta={aperta} onChiudi={() => setAperta(false)} titolo="Codice QR">
        <p className={styles.spiega}>Inquadralo con la fotocamera del telefono per aprire la pagina. Puoi stamparlo su un volantino.</p>
        {immagine ? (
          <>
            <img src={immagine} alt={`Codice QR che porta a ${link}`} className={styles.qr} width="320" height="320" />
            <a href={immagine} download={`${nomeFile}.png`} className={styles.scarica}>
              Scarica l’immagine
            </a>
          </>
        ) : (
          <p role="status">Preparo il codice…</p>
        )}
      </Finestra>
    </>
  )
}
