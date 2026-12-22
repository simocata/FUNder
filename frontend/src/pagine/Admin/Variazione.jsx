import styles from './Panoramica.module.css'

// La differenza con il periodo prima: freccia, segno e percentuale (non solo il colore)
export default function Variazione({ adesso, prima }) {
  // Con zero nel periodo prima non si può calcolare una percentuale
  if (prima === 0) return <span className={styles.neutra}>{adesso === 0 ? 'zero, come prima' : 'nuovo: prima erano 0'}</span>
  const percento = Math.round(((adesso - prima) / prima) * 100)
  if (percento === 0) return <span className={styles.neutra}>stabile</span>
  return (
    <span className={percento > 0 ? styles.su : styles.giu}>
      {percento > 0 ? '▲ +' : '▼ '}
      {percento}%
    </span>
  )
}
