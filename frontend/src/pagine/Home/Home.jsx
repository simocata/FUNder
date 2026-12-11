import styles from './Home.module.css'

// La home: per ora vuota. Qui arriveranno i filtri e l'elenco degli eventi.
export default function Home() {
  return (
    <main className={styles.pagina}>
      <h1 className={styles.titolo}>FUNder</h1>
      <p>Cosa facciamo stasera? Presto qui troverai gli eventi in zona.</p>
    </main>
  )
}
