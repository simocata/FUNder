import styles from './Avatar.module.css'

// La foto profilo; se non c'è, un cerchio con l'iniziale.
export default function Avatar({ foto, nome, dimensione = 96 }) {
  const iniziale = (nome || '?').trim().charAt(0).toUpperCase()
  const stile = { width: dimensione, height: dimensione, fontSize: dimensione / 2.2 }
  return foto ? (
    <img src={foto} alt="" className={styles.avatar} style={stile} />
  ) : (
    <span className={`${styles.avatar} ${styles.iniziale}`} style={stile} aria-hidden="true">
      {iniziale}
    </span>
  )
}
