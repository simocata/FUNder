import styles from './ErroreCaricamento.module.css'

// Quando una parte della pagina non arriva dal server: lo dice e lascia riprovare.
// query: il risultato di useQuery. cosa: con l'articolo, es. "i commenti".
export default function ErroreCaricamento({ query, cosa }) {
  return (
    <p role="alert" className={styles.errore}>
      Non riesco a caricare {cosa}.{' '}
      <button type="button" onClick={() => query.refetch()} disabled={query.isFetching}>
        {query.isFetching ? 'Riprovo…' : 'Riprova'}
      </button>
    </p>
  )
}
