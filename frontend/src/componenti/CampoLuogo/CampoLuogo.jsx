import Campo from '../Campo/Campo.jsx'
import { MenuLuoghi } from './MenuLuoghi.jsx'
import { useMenuLuoghi } from './useMenuLuoghi.js'
import styles from './CampoLuogo.module.css'

// Una casella che, mentre scrivi, propone i luoghi in un menu a tendina.
// Si può sempre ignorare il menu e scrivere quello che si vuole.
export default function CampoLuogo({ valore, onChange, onScelta, ...resto }) {
  const { casella, scritto, menu } = useMenuLuoghi({ valore, onScelta })

  return (
    <div className={styles.involucro}>
      <Campo
        {...resto}
        {...casella}
        valore={valore}
        onChange={(testo) => {
          scritto()
          onChange(testo)
        }}
      />
      <MenuLuoghi {...menu} />
    </div>
  )
}
