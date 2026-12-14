import { useEffect } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import iconaRetina from 'leaflet/dist/images/marker-icon-2x.png'
import icona from 'leaflet/dist/images/marker-icon.png'
import ombra from 'leaflet/dist/images/marker-shadow.png'
import { MapContainer, Marker, TileLayer, useMap, useMapEvents } from 'react-leaflet'
import styles from './Mappa.module.css'

// Con i bundler Leaflet non trova da solo le immagini della puntina (e prova a "indovinarle" male):
// gli togliamo l'indovinello e gli diamo gli indirizzi giusti.
delete L.Icon.Default.prototype._getIconUrl
L.Icon.Default.mergeOptions({ iconRetinaUrl: iconaRetina, iconUrl: icona, shadowUrl: ombra })

const ITALIA = [42.5, 12.5]

// Quando la posizione cambia da fuori (es. "Trova sulla mappa"), la mappa si sposta lì.
function SeguiPosizione({ latitudine, longitudine }) {
  const mappa = useMap()
  useEffect(() => {
    if (latitudine != null && longitudine != null) {
      mappa.setView([latitudine, longitudine], Math.max(mappa.getZoom(), 15))
    }
  }, [mappa, latitudine, longitudine])
  return null
}

function ClicSullaMappa({ onScegli }) {
  useMapEvents({ click: (e) => onScegli(e.latlng.lat, e.latlng.lng) })
  return null
}

/**
 * Una mappa di OpenStreetMap con una puntina.
 * Se c'è onScegli la puntina si trascina e si può cliccare sulla mappa per spostarla (modulo dell'evento);
 * altrimenti è una mappa da guardare (dettaglio dell'evento).
 */
export default function Mappa({ latitudine, longitudine, onScegli, descrizione }) {
  const posizione = latitudine != null && longitudine != null ? [latitudine, longitudine] : null
  return (
    <div className={styles.contenitore} role="group" aria-label={descrizione ?? 'Mappa'}>
      <MapContainer
        center={posizione ?? ITALIA}
        zoom={posizione ? 15 : 5}
        scrollWheelZoom={false}
        className={styles.mappa}
      >
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        {posizione && (
          <Marker
            position={posizione}
            draggable={Boolean(onScegli)}
            eventHandlers={
              onScegli
                ? { dragend: (e) => onScegli(e.target.getLatLng().lat, e.target.getLatLng().lng) }
                : undefined
            }
          />
        )}
        {onScegli && <ClicSullaMappa onScegli={onScegli} />}
        <SeguiPosizione latitudine={latitudine} longitudine={longitudine} />
      </MapContainer>
    </div>
  )
}
