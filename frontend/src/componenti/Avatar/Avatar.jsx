import styles from './Avatar.module.css'
import { comeImmagine, OMINI } from './omini.js'

const SEMPLICE = comeImmagine(OMINI[0].svg)

// La foto profilo; se non c'è, l'omino semplice.
export default function Avatar({ foto, dimensione = 96 }) {
  return <img src={foto || SEMPLICE} alt="" className={styles.avatar} style={{ width: dimensione, height: dimensione }} />
}
