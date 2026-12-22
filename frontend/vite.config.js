import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Il backend Spring Boot in sviluppo
const BACKEND = 'http://localhost:8080'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Proxy: il "citofono interno". Il browser parla solo con localhost:5173;
    // le richieste che iniziano con questi indirizzi Vite le gira al backend.
    // Così niente CORS e i cookie di sessione funzionano senza trucchi.
    proxy: {
      '/api': BACKEND,
      '/media': BACKEND,
      '/condividi': BACKEND,
      '/oauth2': BACKEND,
      '/login/oauth2': BACKEND,
    },
  },
})
