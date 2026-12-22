import { useEffect } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import iconaRetina from 'leaflet/dist/images/marker-icon-2x.png'
import icona from 'leaflet/dist/images/marker-icon.png'
import ombra from 'leaflet/dist/images/marker-shadow.png'
import { MapContainer, Marker, Popup, TileLayer, useMap } from 'react-leaflet'
import { Link } from 'react-router'
import { formattaDataOra, formattaPrezzo } from '../../utilita/date.js'
import styles from './MappaEventi.module.css'

delete L.Icon.Default.prototype._getIconUrl
L.Icon.Default.mergeOptions({ iconRetinaUrl: iconaRetina, iconUrl: icona, shadowUrl: ombra })

// Inquadra tutte le puntine ogni volta che cambia l'elenco
function Inquadra({ punti }) {
  const mappa = useMap()
  useEffect(() => {
    if (punti.length === 0) return
    mappa.fitBounds(L.latLngBounds(punti.map((p) => [p.latitudine, p.longitudine])), { padding: [40, 40], maxZoom: 14 })
  }, [mappa, punti])
  return null
}

// Tutti gli eventi trovati, ognuno con la sua puntina. Un tocco apre una finestrella con il link.
export default function MappaEventi({ punti }) {
  return (
    <div className={styles.contenitore} role="group" aria-label="Mappa degli eventi">
      <MapContainer center={[42.5, 12.5]} zoom={5} scrollWheelZoom={false} className={styles.mappa}>
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        {punti.map((p) => (
          <Marker key={p.id} position={[p.latitudine, p.longitudine]} title={p.titolo}>
            <Popup>
              <strong>
                <Link to={`/eventi/${p.id}`}>{p.titolo}</Link>
              </strong>
              <br />
              {formattaDataOra(p.inizio)}
              <br />
              {p.luogo} · {formattaPrezzo(p.prezzo)}
            </Popup>
          </Marker>
        ))}
        <Inquadra punti={punti} />
      </MapContainer>
    </div>
  )
}
