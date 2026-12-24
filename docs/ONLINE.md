# Mettere FUNder online

FUNder online è **una sola "scatola" Docker**: dentro c'è il backend, che serve anche il sito React già costruito.
Il `Dockerfile` è nella cartella principale.

```
visitatore ──HTTPS──▶ proxy dell'hosting ──▶ scatola FUNder (porta 8080) ──▶ PostgreSQL + PostGIS
                                                    │
                                                    └──▶ disco per le foto (/data/media)
```

## Cosa serve (lo scegli tu)

| Cosa | Esempi | Nota |
|---|---|---|
| Hosting che fa girare Docker | Render, Railway, Fly.io, un VPS (Hetzner, ...) | Deve dare HTTPS e un disco che non si cancella |
| Database PostgreSQL **con PostGIS** | Quello dell'hosting, Neon, Supabase | PostGIS serve per "vicino a me" |
| Servizio email | Brevo, Postmark, Amazon SES, Resend | Con SPF e DKIM sul dominio |
| Dominio | es. funder.it | |
| Backup | Spesso compreso nel database dell'hosting | Anche le foto! |

## Le variabili d'ambiente

Si scrivono nel pannello dell'hosting, **mai** su git. Se ne manca una obbligatoria, il backend non parte (e lo dice nel log).

| Variabile | Obbligatoria | Esempio |
|---|---|---|
| `DATABASE_URL` | sì | `jdbc:postgresql://host:5432/funder` |
| `DATABASE_USERNAME` | sì | `funder` |
| `DATABASE_PASSWORD` | sì | (lunga e casuale) |
| `SITO_INDIRIZZO` | sì | `https://funder.it` (senza barra finale) |
| `SMTP_HOST` | sì | `smtp-relay.brevo.com` |
| `SMTP_PORT` | no (587) | `587` |
| `SMTP_USERNAME` | sì | |
| `SMTP_PASSWORD` | sì | |
| `EMAIL_MITTENTE` | sì | `FUNder <noreply@funder.it>` |
| `GEOCODIFICA_USER_AGENT` | sì | `FUNder/1.0 (https://funder.it/assistenza)` |
| `GOOGLE_CLIENT_ID` | no | vuoto = niente pulsante Google (vedi GOOGLE.md) |
| `MEDIA_CARTELLA` | no (`/data/media`) | |

Il profilo `prod` (`backend/src/main/resources/application-prod.properties`) è già acceso dal Dockerfile.

## Cosa fa già da solo il profilo prod

- legge l'indirizzo vero dei visitatori dal proxy (senza, i limiti anti-abuso bloccherebbero tutti insieme);
- cookie di sessione solo in HTTPS;
- email con login e connessione cifrata;
- spegnimento "gentile" (finisce le richieste in corso), risposte compresse;
- il sito React: le pagine sono servite dal backend, i file di `/assets` restano in memoria nel browser un anno.

## Prova sul proprio computer

```bash
docker build -t funder .
```

Poi, con il database di `docker-compose.yml` acceso:

```bash
docker run --rm -p 8081:8080 -e DATABASE_URL=jdbc:postgresql://host.docker.internal:5432/funder_db -e DATABASE_USERNAME=funder_user -e DATABASE_PASSWORD=... -e SITO_INDIRIZZO=http://localhost:8081 -e SMTP_HOST=host.docker.internal -e SMTP_PORT=1025 -e SMTP_USERNAME=x -e SMTP_PASSWORD=x -e EMAIL_MITTENTE="FUNder <noreply@funder.local>" -e GEOCODIFICA_USER_AGENT="FUNder/prova" funder
```

(Con Mailpit il login SMTP e la connessione cifrata non ci sono: questa prova serve per vedere il sito, non le email.)

## Prima di aprire al pubblico

- [ ] Privacy e Termini scritti davvero (oggi sono pagine "in preparazione")
- [ ] Dominio con SPF, DKIM e DMARC; prova di una email di conferma vera
- [ ] Backup automatici del database e del disco delle foto, e una prova di ripristino
- [ ] Su GitHub: `main` protetto (solo PR con i controlli verdi)
- [ ] Prima di andare online, e poi ogni tanto: `npm audit` nella cartella `frontend` per controllare le librerie (Dependabot è stato tolto a dicembre 2026)
- [ ] Password dell'admin lunga e unica
- [ ] Database non raggiungibile da internet, con una password nuova (mai quella di sviluppo) e un utente che possiede solo il suo database, non un superuser (l'estensione PostGIS la attiva una volta l'amministratore: `CREATE EXTENSION postgis`)
- [ ] Un controllo "il sito è acceso?" su `/actuator/health` (es. UptimeRobot) e la raccolta errori (es. Sentry)
- [ ] Un filtro davanti al sito con limite di richieste (es. Cloudflare)
- [ ] Mappe e indirizzi: con traffico vero serve un fornitore con un piano adatto (le regole di OpenStreetMap e Nominatim vietano l'uso intenso)
