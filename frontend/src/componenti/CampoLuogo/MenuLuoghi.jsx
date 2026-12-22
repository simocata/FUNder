import styles from './CampoLuogo.module.css'

// Il menu a tendina vero e proprio (va messo dentro un contenitore con position: relative)
export function MenuLuoghi({ idElenco, voci, attivo, scegli, etichettaPosizione = 'Usa la tua posizione', className }) {
  const conLuoghi = voci.some((v) => !v.posizione)
  return (
    <ul id={idElenco} role="listbox" className={`${styles.elenco} ${className ?? ''}`} hidden={voci.length === 0}>
      {voci.map((voce, i) => (
        <li
          key={voce.posizione ? 'posizione' : `${voce.nome}|${voce.indirizzo}`}
          id={`${idElenco}-${i}`}
          role="option"
          aria-selected={i === attivo}
          className={`${styles.voce} ${voce.posizione ? styles.posizione : ''}`}
          // mousedown prima del "blur": altrimenti il menu si chiude prima del clic
          onMouseDown={(e) => e.preventDefault()}
          onClick={() => scegli(voce)}
        >
          <span className={styles.icona} aria-hidden="true">
            {voce.posizione ? (
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round">
                <path d="M21 3 3 10.5l7.5 3 3 7.5L21 3Z" />
              </svg>
            ) : (
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2">
                <path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21Z" />
                <circle cx="12" cy="9.5" r="2.5" />
              </svg>
            )}
          </span>
          {voce.posizione ? (
            <span className={styles.testo}>
              <strong>{etichettaPosizione}</strong>
            </span>
          ) : (
            <span className={styles.testo}>
              <strong>{voce.nome || voce.indirizzo}</strong>
              {voce.nome && <span>{voce.indirizzo}</span>}
            </span>
          )}
        </li>
      ))}
      {/* La licenza di OpenStreetMap chiede di dire da dove vengono i dati */}
      {conLuoghi && (
        <li role="presentation" className={styles.fonte}>
          Dati © OpenStreetMap
        </li>
      )}
    </ul>
  )
}
