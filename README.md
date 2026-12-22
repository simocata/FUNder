# FUNder

Una vetrina di eventi nella tua zona: si guardano senza account, si pubblicano e si seguono i profili registrandosi.

Backend Spring Boot (Java 21), frontend React + Vite, database PostgreSQL/PostGIS.

## Accendere tutto in sviluppo

1. Crea il file della password (solo la prima volta): copia `.env.example`, chiamalo `.env` e scegli una password.
2. Database e posta finta:

   ```bash
   docker compose up -d
   ```

3. Backend (porta 8080), da IntelliJ con `BackendApplication` oppure:

   ```bash
   cd backend && ./mvnw spring-boot:run
   ```

4. Sito (porta 5173):

   ```bash
   cd frontend && npm install && npm run dev
   ```

Il sito è su http://localhost:5173, le email di prova su http://localhost:8025.

## Test

```bash
cd backend && ./mvnw test
```

Usano il database `funder_test` (si crea da solo), non quello di sviluppo. Per il frontend: `npm run lint` e `npm run build`.

## Documenti

- [Analisi](docs/ANALISI.md) · [Architettura](docs/ARCHITETTURA.md) · [Flusso Git](docs/FLUSSO_GIT.md)
- [Accesso con Google](docs/GOOGLE.md)
- [Mettere il sito online](docs/ONLINE.md) · [Checkup di sicurezza](docs/CHECKUP_SICUREZZA.md)
- [Guida illustrata (PDF)](docs/GUIDA_FUNder.pdf)
