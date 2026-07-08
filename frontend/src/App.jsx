import { useEffect, useState } from 'react'
import './App.css'

function App() {
  const [backendData, setBackendData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    // Chiamiamo l'endpoint di Spring Boot
    fetch('http://localhost:8080/api/test')
      .then((res) => {
        if (!res.ok) throw new Error('Errore nella risposta del server')
        return res.json()
      })
      .then((data) => setBackendData(data))
      .catch((err) => setError(err.message))
  }, [])

  return (
    <div style={{ padding: '40px', fontFamily: 'sans-serif', textAlign: 'center' }}>
      <h1>🚀 FUNder Frontend</h1>
      <p>Stato del collegamento con il Backend Spring Boot:</p>
      
      <hr style={{ margin: '20px 0', borderColor: '#444' }} />

      {error && (
        <div style={{ color: '#ff4a4a', padding: '10px', background: '#2a1b1b', borderRadius: '5px' }}>
          ❌ Errore: {error} (Controlla se il backend è acceso e se hai abilitato il CORS!)
        </div>
      )}

      {backendData ? (
        <div style={{ color: '#4affa6', padding: '20px', background: '#1b2a22', borderRadius: '5px' }}>
          <h3>✅ Connessione Riuscita!</h3>
          <p><strong>Messaggio dal Backend:</strong> {backendData.message}</p>
          <p><strong>Status:</strong> {backendData.status}</p>
        </div>
      ) : (
        !error && <p>Caricamento dati dal backend...</p>
      )}
    </div>
  )
}

export default App