import styles from './Pulsante.module.css'

// variante: "primario" (colorato) oppure "secondario" (solo bordo)
export default function Pulsante({ variante = 'primario', children, ...resto }) {
  return (
    <button className={`${styles.pulsante} ${styles[variante]}`} {...resto}>
      {children}
    </button>
  )
}
