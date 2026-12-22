import home from '../../pagine/Home/Home.module.css'

// Mentre gli eventi arrivano: schede "vuote" che pulsano, così la pagina non salta quando arrivano.
export default function Segnaposto({ quante = 3, testo = 'Carico gli eventi…' }) {
  return (
    <>
      <p role="status" className={home.nascostoAgliOcchi}>
        {testo}
      </p>
      <ul className={home.elenco} aria-hidden="true">
        {Array.from({ length: quante }, (_, i) => (
          <li key={i} className={home.segnaposto} />
        ))}
      </ul>
    </>
  )
}
