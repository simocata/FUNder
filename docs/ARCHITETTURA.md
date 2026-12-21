# FUNder — Documento di architettura

> Il documento di analisi (`ANALISI.md`) dice **cosa** deve fare FUNder.
> Questo documento dice **come** lo costruiamo: quali strumenti usiamo e come sono organizzati i pezzi.
> Si aggiorna ogni volta che prendiamo una nuova decisione tecnica.

---

## In breve

| Argomento | Decisione |
|---|---|
| Database | Solo **PostgreSQL** (con **PostGIS**), niente MongoDB |
| Backend | Spring Boot a **tre strati** (controller / service / repository), **DTO**, package **per funzionalità**, **Flyway** |
| Login | **Sessioni** con cookie (Spring Security), password con **BCrypt**, link via email usa e getta, **Accedi con Google** |
| API | REST sotto `/api/`, nomi in italiano, JSON, pagine da 20, errori in formato unico |
| Distanza | Geocoding con **Nominatim** + puntina trascinabile, mappe **Leaflet**, ricerca con PostGIS |
| Foto | File sul server (disco, poi S3), nel database solo il percorso, ridimensionate e senza dati GPS |
| Frontend | React + **React Router**, **TanStack Query**, proxy di Vite, JavaScript, CSS Modules |
| Codice di prova | Resta su `sandbox/tech-test` come archivio; il codice vero riparte da `develop` |

---

## 1. Il database

**Decisione: un solo database, PostgreSQL.** MongoDB viene tolto dal progetto.

**Perché:**
- I dati di FUNder (account, eventi, foto, categorie, chi segue chi) hanno una forma precisa e sono **collegati tra loro**: ogni evento appartiene a un account, ha delle categorie e ha delle foto; gli account si seguono tra loro. È proprio il lavoro di un database relazionale.
- Con account ed eventi in due database diversi, operazioni come "sospendi l'utente e nascondi i suoi eventi", "massimo N eventi attivi per utente" o "i prossimi eventi dei profili che segui" diventerebbero complicate, e i dati potrebbero non essere più allineati (eventi "orfani").
- Un database solo vuol dire una sola cosa da configurare, salvare e imparare.

**E se servono campi nuovi?** Aggiungere o togliere un'informazione **non** vuol dire cambiare database: si aggiunge una colonna alla tabella.

**E se gli eventi hanno informazioni diverse tra loro?** L'evento ha:
- **colonne normali** per i campi comuni a tutti (titolo, date, prezzo, indirizzo, coordinate…), usati anche per i filtri;
- una colonna **`dettagli_extra`** di tipo **JSONB** (un "foglio libero" dentro la tabella) per le informazioni facoltative che cambiano da evento a evento. All'inizio può restare vuota.

**In futuro:** se arriverà una parte davvero adatta a un altro tipo di database (per esempio i messaggi in tempo reale della lobby di gruppo), si valuterà allora, solo per quella parte.

**Cosa cambia nel codice (fase di sviluppo):** togliere MongoDB da `docker-compose.yml`, `pom.xml` e `application.properties`.

---

## 2. Come è organizzato il backend

**Decisione: tre strati, DTO, package per funzionalità, Flyway.**

### I tre strati (come in un ristorante)

| Strato | Nel ristorante | Cosa fa |
|---|---|---|
| **Controller** | Il cameriere | Riceve la richiesta dal sito, controlla che il "foglietto" sia compilato bene, sa chi la sta facendo e la passa al service. Non decide niente. |
| **Service** | Lo chef | Contiene **tutte le regole** dell'analisi: email verificata, niente date nel passato, massimo N eventi attivi, solo il proprietario modifica i suoi eventi… |
| **Repository** | Il magazziniere | Legge e scrive nel database. Non conosce le regole. |

```
 Sito ──Request DTO──▶ Controller ──▶ Service ──▶ Repository ──▶ Database
 Sito ◀──Response DTO── Controller ◀── Service ◀── Repository ◀──
```

### I DTO (il foglietto dell'ordine e il piatto)

- Le **entità** (le classi che rappresentano le tabelle, es. `Account`, `Evento`) **non escono mai dal backend**.
- Quello che **entra** è un DTO con solo i campi previsti (es. `NuovoEventoRequest`): un utente non può infilare campi come "visibile" o "proprietario".
- Quello che **esce** è un DTO con solo i campi che quella persona può vedere:
  - `ProfiloPubblicoResponse`: username, nome, foto, bio, link. **Mai** email né data di nascita.
  - `EventoResponse`: l'evento più un riquadro `organizzatore` (username, nome, foto).
  - `MioAccountResponse`: lo vede solo il proprietario, e contiene anche l'email.

Così la regola "email e data di nascita sempre private" è garantita dal codice.

### Package per funzionalità

Una cartella per ogni "argomento" dell'app, con dentro controller, service, repository, entità e DTO di quell'argomento:

```
com.funder.backend
 ├── account/      registrazione, login con email o username, verifica email,
 │                 password dimenticata, eliminazione account
 ├── profilo/      pagina pubblica /@username, modifica profilo,
 │                 segui / non seguire più
 ├── evento/       crea, modifica, cerca, filtra, "dai profili che segui"
 ├── categoria/
 ├── foto/         foto degli eventi e foto profilo
 ├── email/        invio delle email (verifica, nuova password)
 ├── admin/        nascondi o cancella evento, sospendi utente
 ├── sicurezza/    configurazione login e ruoli (UTENTE / ADMIN)
 └── comune/       gestione errori, configurazione
```

### Flyway (il diario dei lavori del database)

- Ogni modifica alle tabelle è un file SQL numerato in `src/main/resources/db/migration/` (`V1__crea_tabelle.sql`, `V2__…`).
- Al posto di `spring.jpa.hibernate.ddl-auto=update` si usa `validate`: Hibernate controlla soltanto che le classi Java corrispondano alle tabelle, senza cambiarle da solo.
- Vantaggi: si sa sempre com'è fatto il database e come ci si è arrivati, e chiunque scarichi il progetto ottiene le stesse tabelle.

---

## 3. Login, password e ruoli

**Decisione: sessioni con cookie (Spring Security), password con BCrypt, link via email usa e getta, accesso con Google nella v1.**

### Come si resta loggati: sessioni (non JWT)

- Al login il backend dà al browser un **gettone** (l'id di sessione) dentro un **cookie `HttpOnly`**: il JavaScript del sito non lo può leggere, quindi uno script malevolo non può rubarlo.
- Il backend tiene il "registro dei gettoni" **in PostgreSQL** (Spring Session JDBC): se il backend si riavvia, nessuno viene buttato fuori.
- Nel registro ogni sessione porta come nome l'**id dell'account**: così si possono chiudere tutte le sessioni di una persona (cambio password, sospensione, eliminazione).
- **Niente sessioni per i visitatori anonimi**: la cache delle richieste di Spring Security è spenta (in un'API non serve e creerebbe una riga nel database, valida 30 giorni, per ogni visitatore).
- Il cookie di sessione (`SESSION`) è `HttpOnly`. Il timbro CSRF viaggia in un cookie leggibile dal sito (`XSRF-TOKEN`) e va rimandato nell'intestazione `X-XSRF-TOKEN`.
- `GET /api/me` risponde **401** a chi non ha fatto login: il sito lo interpreta come "nessun utente".
- **Login:** stesso messaggio per email sconosciuta e password sbagliata, e un confronto di password finto quando l'account non esiste (stessi tempi di risposta). Un account sospeso lo scopre solo chi ha la password giusta. BCrypt legge al massimo **72 byte** (non caratteri): la registrazione e il cambio password rifiutano password più lunghe con un errore chiaro.
- **Perché non JWT:** con le sessioni, sospensione, eliminazione dell'account e cambio password hanno effetto **subito** (si cancella la sessione). Un JWT invece resta valido fino alla scadenza, e per rimediare servono refresh token e liste nere. Se in futuro serviranno davvero, i JWT si potranno aggiungere.
- Con i cookie serve la protezione **CSRF** (contro i siti che provano a fare richieste a nome tuo): la attiviamo con Spring Security.

### Password: BCrypt

- Le password vengono trasformate con **BCrypt** (un hash: come un tritacarne, non si torna indietro). Al login si "macina" la password scritta e si confrontano i due risultati.
- Nessuno, nemmeno l'admin, può leggere le password.
- Minimo 8 caratteri (dall'analisi).

### Link via email (verifica e password dimenticata)

Stesso meccanismo per entrambi, una **chiave usa e getta**:
1. Il backend genera un codice casuale lunghissimo e salva nella tabella `token_email` **solo la sua impronta** (hash SHA-256, non il codice vero), con tipo (`VERIFICA` / `RESET_PASSWORD`) e scadenza (**24 ore** per la verifica, **1 ora** per la password). Così chi leggesse il database non potrebbe usare i link. Un nuovo link dello stesso tipo cancella il precedente.
2. Manda un'email con il link.
3. Al clic controlla che il codice esista, non sia scaduto e non sia già stato usato, fa l'azione e **cancella il codice**.

Regole in più:
- "Password dimenticata" risponde **sempre** "se l'email esiste, ti abbiamo scritto", così non si può scoprire chi è iscritto.
- Dopo un cambio password, **tutte le sessioni** di quell'account vengono chiuse.
- Le email vengono spedite **in sottofondo** e solo **dopo** che il database ha salvato: se il salvataggio fallisce non parte nessuna email, e un server di posta lento non fa aspettare la persona (né rivela se un'email è iscritta).
- Il link di "password dimenticata" non si "brucia" se la nuova password non è valida; gli account sospesi non ricevono il link.
- **In sviluppo** le email finiscono in **Mailpit**, una casella di posta finta avviata con `docker-compose`, visibile dal browser. Il servizio vero per l'invio in produzione è un punto aperto.

### Accesso con Google (OAuth2 / OpenID Connect)

- Pulsante **"Continua con Google"**: la persona sceglie l'account su una pagina di Google, Google rimanda a FUNder un messaggio firmato con email (già verificata) e codice dell'utente. FUNder **non vede mai** la password di Google.
- Dopo l'accesso, FUNder dà **la stessa sessione** del login normale.
- **Primo accesso:** l'account viene creato con "registrazione completata = no" e la persona vede la pagina **"Completa la registrazione"** (username, data di nascita, termini e privacy). Finché non la completa, non può fare nulla.
- **Email già registrata:** Google viene **collegato** all'account esistente (Google garantisce che l'email è sua).
- **Password facoltativa:** chi entra solo con Google non ce l'ha; se la vuole, usa "password dimenticata".
- **Nel database:** tabella `accesso_esterno` (account, fornitore = `GOOGLE`, codice dell'utente presso Google). Si identifica la persona con il codice Google, non con l'email (l'email Google può cambiare). In futuro "Accedi con Apple" sarà solo un altro fornitore.
- **Fuori dal codice:** un progetto gratuito sulla Google Cloud Console per ottenere client ID e segreto. Il segreto **non va mai su git**: si passa con una variabile d'ambiente.
- **Ordine di lavoro:** prima il login classico funzionante, poi Google sopra. Il database è pronto per Google fin dall'inizio.

### Chi può fare cosa

| Chi | Come lo riconosce il backend | Cosa può fare |
|---|---|---|
| Visitatore | Nessuna sessione | Leggere eventi, profili e categorie |
| Utente | Sessione valida, ruolo `UTENTE` | Profilo, segui. **Pubblicare solo con email verificata** (regola nel service) |
| Admin | Sessione valida, ruolo `ADMIN` | Tutto ciò che sta sotto `/api/admin/…` |
| Sospeso | — | Non può fare login; le sue sessioni vengono chiuse |

### Altri dettagli decisi

- **Login con email o username:** se il testo contiene "@" si cerca per email, altrimenti per username.
- **Username:** salvato sempre **in minuscolo**, con vincolo di unicità nel database. Gli username riservati (`admin`, `funder`, `support`…) stanno in una lista nel backend.
- **Account admin:** creato con un file Flyway o a mano nel database, mai dal sito.
- **Eliminazione dell'account:** si cancellano davvero l'account, i suoi eventi con le foto, la foto profilo, i suoi "segui" (in entrambe le direzioni), i token e le sessioni. Per confermare si chiede la password, oppure, per chi entra solo con Google, di riscrivere lo username.

---

## 4. Le API REST

**Decisione: il "menù" qui sotto, tutto sotto `/api/`, nomi in italiano, risposte in JSON (DTO).**

Legenda: 🔓 aperto a tutti · 👤 serve il login · 🛡️ solo admin

### Login e account (`account/`)

| | Endpoint | A cosa serve |
|---|---|---|
| 🔓 | `POST /api/auth/registrazione` | Registrazione con email, password, username, data di nascita |
| 🔓 | `GET /api/auth/username-disponibile?username=…` | Controllo immediato dello username mentre si scrive |
| 🔓 | `POST /api/auth/verifica-email` | Conferma dell'email con il token del link |
| 🔓 | `POST /api/auth/login` | Login con email o username + password |
| 🔓 | `GET /oauth2/authorization/google` | "Continua con Google" (fornito da Spring Security) |
| 👤 | `POST /api/auth/completa-registrazione` | Username, data di nascita e termini dopo il primo accesso con Google |
| 👤 | `POST /api/auth/logout` | Logout |
| 🔓 | `POST /api/auth/password-dimenticata` | Richiesta del link per una nuova password |
| 🔓 | `POST /api/auth/reimposta-password` | Nuova password con il token del link |

### Il mio account (`/api/me` = chi è loggato)

| | Endpoint | A cosa serve |
|---|---|---|
| 👤 | `GET /api/me` | I miei dati (email compresa); dice anche al sito se sono loggato |
| 👤 | `PATCH /api/me/profilo` | Modifica di nome, bio, link, username |
| 👤 | `PUT /api/me/foto` · `DELETE /api/me/foto` | Foto profilo |
| 👤 | `GET /api/me/eventi` | I miei eventi, anche quelli nascosti dall'admin |
| 👤 | `DELETE /api/me` | Eliminazione dell'account (con conferma) |

### Profili e "segui" (`profilo/`)

| | Endpoint | A cosa serve |
|---|---|---|
| 🔓 | `GET /api/profili/{username}` | Pagina pubblica `/@username` |
| 🔓 | `GET /api/profili/{username}/eventi` | Prossimi eventi di quel profilo |
| 👤 | `POST /api/profili/{username}/segui` | Segui |
| 👤 | `DELETE /api/profili/{username}/segui` | Non seguire più |

### Eventi e categorie (`evento/`, `categoria/`)

| | Endpoint | A cosa serve |
|---|---|---|
| 🔓 | `GET /api/eventi?…filtri…` | Ricerca con filtri (vedi sotto) |
| 🔓 | `GET /api/eventi/{id}` | Dettaglio di un evento |
| 👤 | `GET /api/eventi/seguiti` | "Dai profili che segui" |
| 👤 | `POST /api/eventi` | Pubblica (solo con email verificata) |
| 👤 | `PUT /api/eventi/{id}` | Modifica (solo il proprietario) |
| 👤 | `DELETE /api/eventi/{id}` | Cancella (solo il proprietario) |
| 🔓 | `GET /api/categorie` | Lista delle categorie attive |

### Admin (`admin/`)

| | Endpoint | A cosa serve |
|---|---|---|
| 🛡️ | `GET /api/admin/eventi` · `GET /api/admin/account` | Elenchi completi, con ricerca |
| 🛡️ | `PATCH /api/admin/eventi/{id}` | Nascondi / mostra un evento |
| 🛡️ | `DELETE /api/admin/eventi/{id}` | Cancella un evento |
| 🛡️ | `POST /api/admin/account/{id}/sospendi` · `/riattiva` | Sospendi / riattiva un utente |
| 🛡️ | `POST /api/admin/categorie` · `PUT /api/admin/categorie/{id}` | Aggiungi, rinomina, attiva/disattiva categorie |

Le categorie **non si cancellano, si disattivano**, così gli eventi che le usano non restano "senza categoria".

### La ricerca con i filtri

```
GET /api/eventi?categorie=musica,bere&lat=45.46&lng=9.19&raggioKm=10
               &prezzoMax=15&dal=2026-12-12T18:00:00Z&al=2026-12-13T04:00:00Z&pagina=0
```

- **Tutti i filtri sono facoltativi** e si combinano tra loro.
- **"Stasera" / "questo weekend" li calcola il sito** in base all'ora locale di chi guarda e li manda come intervallo `dal`/`al`. Nel database le date sono salvate con il fuso orario (`TIMESTAMPTZ`).
- Per default si mostrano solo eventi **visibili** e **non ancora finiti**.
- **Pagine da 20 risultati** (`pagina=0, 1, 2…`).
- **Ordine:** per data di inizio; per distanza se è stata data una posizione.

### Gli errori

Sempre con un codice HTTP standard e lo stesso formato JSON:

| Codice | Significa | Esempio |
|---|---|---|
| 400 | Dati sbagliati | "La data non può essere nel passato" |
| 401 | Non sei loggato | Pubblicare senza login |
| 403 | Non hai il permesso | Modificare l'evento di un altro |
| 404 | Non esiste | Evento cancellato |
| 409 | Conflitto | "Username già preso" |

```json
{ "codice": "DATA_NEL_PASSATO", "messaggio": "La data non può essere nel passato", "campo": "inizio" }
```

Come si caricano le foto: vedi sezione 6.

---

## 5. Distanza e coordinate

**Decisione: geocoding con Nominatim (OpenStreetMap) chiamato dal backend, puntina trascinabile sulla mappa, mappe con Leaflet, PostGIS in modalità "leggera".**

### Dall'indirizzo alle coordinate (geocoding)

- Si usa **Nominatim** (OpenStreetMap): gratuito, con regole d'uso da rispettare (massimo 1 richiesta al secondo, un "User-Agent" che dica chi siamo, niente suggerimenti automatici mentre si scrive, citare OpenStreetMap).
- Il geocoding avviene **solo quando si crea o modifica un evento**, non durante le ricerche: le coordinate restano salvate nel database.
- **È il backend a chiamare Nominatim**, così le regole d'uso si rispettano in un solo punto.
- Il codice che parla con Nominatim sta dietro un'interfaccia **`Geocoder`**: per passare a Google o a un altro fornitore si cambia solo quel pezzo.
- **Puntina sulla mappa:** nel modulo dell'evento si scrive l'indirizzo, si preme "Trova sulla mappa", compare una puntina e la si può **trascinare** nel punto esatto. Le coordinate salvate sono quelle della puntina. Così si risolvono le imprecisioni e i luoghi senza indirizzo preciso.

### La posizione di chi cerca

- Il browser chiede il permesso di usare la posizione (geolocalizzazione).
- Se viene negato, si può scrivere una città, che il backend geocodifica.
- La posizione di chi cerca **non viene mai salvata**.

### Le mappe nel sito

- Libreria **Leaflet** con le mappe di OpenStreetMap: puntina nel modulo dell'evento, mappa piccola nel dettaglio.

### Misurare le distanze: PostGIS "leggero"

- **PostGIS** è un'estensione gratuita e open source di PostgreSQL che sa fare calcoli geografici ("entro 10 km", "quanto dista") in modo corretto e veloce, con un indice apposito.
- In `docker-compose.yml` l'immagine `postgres:16-alpine` diventa **`postgis/postgis:16-3.5`** (lo stesso PostgreSQL con PostGIS incluso).
- Nel codice Java l'evento ha solo **`latitudine` e `longitudine`** (numeri normali). Niente librerie geografiche in Java.
- Nel database (file Flyway) c'è una colonna `posizione` di tipo `geography`, **calcolata automaticamente** da latitudine e longitudine, con un indice GiST.
- L'unica query che usa PostGIS è **la ricerca degli eventi**, scritta in SQL nell'`EventoRepository` (`ST_DWithin` per il raggio, `ST_Distance` per l'ordinamento).

---

## 6. Le foto

**Decisione: file sul server (disco locale ora, storage tipo S3 online), nel database solo il percorso; controllo all'ingresso, ridimensionamento senza dati GPS, invio insieme al modulo.**

### Dove stanno

- **Nel database** c'è solo una **chiave** (il percorso relativo), es. `eventi/7f3a9c….jpg`.
- **Il file** sta:
  - **in sviluppo e all'inizio:** in una cartella sul disco del server, `media/eventi/` e `media/profili/`. La cartella è configurabile in `application.properties` ed è **esclusa da git** (`.gitignore`);
  - **online:** in uno **storage tipo S3** (Amazon S3, Cloudflare R2…), economico e sicuro anche se il server si rompe.
- Il codice che salva e cancella i file sta dietro un'interfaccia **`ArchivioFile`** (versione "disco locale" ora, versione "S3" dopo): il resto dell'app non cambia.
- **Perché non lasciarle sul dispositivo di chi pubblica:** un telefono può essere spento o senza campo, non accetta connessioni da internet e può perdere la foto; inoltre esporrebbe il dispositivo a chiunque. Tutte le app (Instagram, WhatsApp…) caricano le foto sui propri server.
- **Costi:** una foto ridimensionata pesa circa 300 KB, quindi 1.000 eventi × 3 foto ≈ 1 GB, che costa pochi centesimi al mese (alcuni servizi danno i primi GB gratis).

### Controllo all'ingresso

1. **Peso:** massimo 5 MB per le foto degli eventi, 2 MB per la foto profilo.
2. **Tipo vero:** solo JPEG, PNG, WebP, verificato leggendo **il contenuto** del file, non il nome.
3. **Nome casuale:** il file viene salvato con un nome generato (UUID), **mai** con il nome originale.
4. **Ridimensionamento:** si salvano **due versioni in JPEG**: grande (max 1600 px di lato) e miniatura (max 400 px).
5. **Rimozione dei dati EXIF** (tra cui le coordinate GPS di dove è stata scattata la foto): avviene automaticamente rielaborando l'immagine.

### Come arrivano

- **Foto degli eventi:** insieme ai dati dell'evento, in un'unica richiesta **multipart** (`POST /api/eventi`, `PUT /api/eventi/{id}`). In modifica la richiesta dice quali foto tenere e quali aggiungere. Il controllo "da 1 a 3 foto" è una regola del service.
- **Foto profilo:** da sola, con `PUT /api/me/foto`.

### Come si vedono e quando si cancellano

- Il backend serve i file all'indirizzo `/media/…`; i DTO contengono già l'indirizzo completo della versione grande e della miniatura.
- Quando si cancella un evento, si toglie una foto o si elimina un account, **si cancellano anche i file** (dopo che il database ha confermato la cancellazione).

---

## 7. Il frontend React

**Decisione: React Router, pagine elencate qui sotto, cartelle per ruolo, un unico "centralino" per le chiamate con TanStack Query, proxy di Vite, JavaScript e CSS Modules.**

### Le pagine (React Router)

| Indirizzo | Pagina | Chi la vede |
|---|---|---|
| `/` | Home: filtri, elenco eventi, "Dai profili che segui" | Tutti ("seguiti" solo da loggati) |
| `/eventi/:id` | Dettaglio evento con mappa piccola | Tutti |
| `/@username` | Profilo pubblico con pulsante Segui | Tutti |
| `/accedi` · `/registrati` | Login (anche Google) e registrazione | Visitatori |
| `/verifica-email` · `/password-dimenticata` · `/reimposta-password` | Pagine dei link via email | Tutti |
| `/completa-registrazione` | Username e data di nascita dopo Google | Loggati con registrazione incompleta |
| `/eventi/nuovo` · `/eventi/:id/modifica` | Modulo evento con puntina sulla mappa | Loggati |
| `/i-miei-eventi` | I miei eventi | Loggati |
| `/impostazioni` | Profilo, foto, username, elimina account | Loggati |
| `/admin` | Eventi, account, categorie | Solo admin |
| `/privacy` · `/termini` | Informativa privacy e termini d'uso | Tutti |
| altro | "Pagina non trovata" | Tutti |

- Le pagine riservate rimandano ad `/accedi` (e poi tornano dove si era). È solo una comodità: **la sicurezza vera è nel backend**.

### Le cartelle

```
frontend/src/
 ├── pagine/         una cartella per pagina (Home, DettaglioEvento, Profilo, …)
 ├── componenti/     mattoncini riusati (SchedaEvento, Filtri, MappaPuntina,
 │                   PulsanteSegui, CaricaFoto, …)
 ├── api/            tutte le chiamate al backend (client.js, eventi.js, auth.js,
 │                   profili.js, admin.js)
 ├── autenticazione/ "chi sono?" (Context React con l'utente loggato)
 └── utilita/        aiuti vari (es. calcolo di "stasera" e "questo weekend")
```

### Le chiamate al backend

- **Un unico "centralino"** (`api/client.js`) basato su `fetch`: invia il cookie di sessione, aggiunge il token CSRF e trasforma gli errori del backend (formato unico, sezione 4) in messaggi leggibili.
- Le pagine usano solo funzioni semplici (`cercaEventi(filtri)`, `segui(username)`…), mai `fetch` direttamente.
- **TanStack Query** gestisce caricamento, errori, memoria delle risposte e aggiornamento degli elenchi dopo un'azione.

### "Chi sono?"

- All'avvio il sito chiama `GET /api/me` e mette il risultato in un **Context** React: tutte le pagine sanno se si è loggati, se si è admin e se la registrazione è completa.

### Il proxy di Vite (sviluppo)

- Vite gira al backend (`localhost:8080`) tutte le richieste che iniziano con `/api`, `/media`, `/oauth2` e `/login/oauth2`. Il browser vede un solo indirizzo (`localhost:5173`): i cookie funzionano senza trucchi e le annotazioni `@CrossOrigin` vengono tolte.
- Online: sito e backend sotto lo stesso dominio (vedi punti aperti).

### Altre scelte

- **JavaScript** (come oggi). TypeScript si potrà valutare più avanti.
- **Mobile first**: si progetta prima per il telefono.
- **CSS Modules** (già inclusi in Vite): CSS normale, un file per componente.
- **Mappe:** `react-leaflet`.

---

## 8. Il codice di prova e l'ordine di costruzione

**Decisione: il ramo `sandbox/tech-test` è un "quaderno di brutta": resta come archivio e non viene unito. Il codice vero riparte pulito da `develop`.**

### Cosa succede al codice di prova

| Cosa | Destino |
|---|---|
| `TestUser`, `TestUserController`, `TestUserRepository` | Non entrano nel codice vero (password in chiaro ed esposte). Il vero `Account` nasce da zero |
| `TestController` (`/api/test`) | Sostituito da Spring Boot **Actuator** (`/actuator/health`) |
| `@CrossOrigin` nei controller | Tolti (c'è il proxy di Vite) |
| `App.jsx` di prova | Sostituito dalla struttura con pagine e router |
| Sistemazione della configurazione di Lombok nel `pom.xml` | Da riportare |
| `docs/ANALISI.md`, `docs/ARCHITETTURA.md` | Da salvare su `develop` |
| Ramo `sandbox/tech-test` | Tenuto come archivio, da cancellare più avanti |
| Ramo `feature/backend-setup` | Contiene il setup iniziale (Spring Boot, React + Vite, docker-compose), che **non è ancora su `develop`**: va unito a `develop`, poi si può cancellare |

### Come si usano i rami

- **`main`**: solo versioni funzionanti.
- **`develop`**: dove si uniscono i pezzi finiti.
- **`feature/nome-cosa`**: un ramo per ogni pezzo di lavoro, parte da `develop` e ci torna.

### L'ordine di costruzione

Ogni passo è un ramo `feature/…`. Dal più fondamentale a quello che si appoggia sugli altri:

1. **Pulizia e fondamenta:** via MongoDB, immagine PostGIS, Flyway, Mailpit, Actuator, proxy di Vite, nuova struttura delle cartelle (backend e frontend).
2. **Account:** registrazione, verifica email, login/logout con email o username, password dimenticata.
3. **Categorie ed eventi:** crea, modifica, cancella (senza foto), elenco e dettaglio.
4. **Foto:** foto degli eventi e foto profilo.
5. **Ricerca e mappa:** filtri, distanza con PostGIS, geocoding con la puntina.
6. **Profili e "segui":** pagina `/@username`, segui, "Dai profili che segui", impostazioni, eliminazione account.
7. **Admin:** nascondi, cancella, sospendi, categorie.
8. **Accedi con Google.**

---

## 9. Punti aperti

Cose da decidere più avanti, quando serviranno:

- **Dove mettere FUNder online** (hosting): sito e backend sotto lo stesso dominio, con HTTPS. Da scegliere prima del lancio.
- **Servizio per l'invio delle email in produzione** (un fornitore SMTP). In sviluppo c'è Mailpit.
- **Fornitore dello storage per le foto** (Amazon S3, Cloudflare R2…), quando si va online.
- **Backup del database**: ogni quanto e dove.
- ~~**Limite ai tentativi** di login, registrazione e "password dimenticata"~~ fatto in v0.9 (`sicurezza/Limitatore`, in memoria). Online serve configurare l'indirizzo vero del visitatore dietro il proxy.
- **Numero massimo di eventi attivi per utente** e **lunghezze massime** dei campi (titolo, descrizione): l'analisi dice che ci sono, ma i numeri sono da fissare quando si scrive il codice degli eventi.
- **Pulizia degli eventi passati**: se e dopo quanto tempo cancellare eventi finiti e foto, per risparmiare spazio.
- **Geocoding e mappe a pagamento**, se il traffico crescerà oltre quello che i server gratuiti di OpenStreetMap permettono (il cambio è facile grazie all'interfaccia `Geocoder`).
- **Testi dell'informativa privacy e dei termini d'uso**: chi li scrive e con quale aiuto.
- **Test automatici**: JUnit + MockMvc (e un server vero per i controlli sui cookie) contro un database separato, `funder_test`, creato da solo nello stesso PostgreSQL di `docker-compose`.
- **TypeScript** nel frontend: da valutare più avanti.

---

## Storico delle decisioni

- **v0.1:** prima versione completa dell'architettura (sezioni 1–8), scritta sulla base di `ANALISI.md` v0.5.
- **v0.2** (dal passo 2, Account): nel database si salva l'impronta dei link via email, non il codice; sessioni con nome = id account e nessuna sessione per gli anonimi; email in sottofondo; regole di login e limite di 72 byte per la password; scelta dei test.
- **v0.3** (dal passo 3, Eventi): le coordinate di un evento per ora si scrivono a mano o si prendono dalla posizione del dispositivo (puntina sulla mappa e ricerca per distanza arrivano col passo 5); "finito" = ora di fine passata, oppure, senza ora di fine, 6 ore dopo l'inizio; massimo 20 eventi in programma per persona; link esterno solo http/https.
- **v0.4** (dal passo 4, Foto): formati accettati JPEG, PNG e WebP (WebP con la libreria `imageio-webp`); le foto si ridisegnano da zero (niente EXIF/GPS) e **non si ruotano in base all'orientamento EXIF**, quindi alcune foto scattate in verticale dal telefono possono comparire girate (da sistemare più avanti); chi elimina un account dovrà far cancellare anche i file delle foto dei suoi eventi (il database cancella le righe da solo, i file no: si farà con il passo 6); cartella dei media in `funder.media.cartella` (default `backend/media`, esclusa da git).
- **v0.5** (dal passo 5, Ricerca e mappa): `GET /api/eventi` accetta `lat`, `lng`, `raggioKm` (default 25 km, massimo 200) e in quel caso ordina per distanza e restituisce `distanzaKm`; `GET /api/geocodifica?q=` è **pubblico** (serve anche a chi cerca per città) e ricorda in memoria le ultime 500 ricerche; dettaglio: la distanza non si calcola mai senza posizione, e la posizione di chi cerca non viene salvata; le mappe (Leaflet) si scaricano solo nelle pagine che le usano.
- **v0.6** (dal passo 6, Profili): profilo pubblico su `/@username` (`GET /api/profili/{username}` e `/eventi` sono pubblici; mai email né data di nascita; un profilo sospeso o con registrazione incompleta risulta inesistente); "segui" in una tabella `segue` (V7, niente seguire se stessi, seguire due volte non dà errore); `GET /api/eventi/seguiti` per "Dai profili che segui" (max 1000 seguiti considerati); modifica del profilo con `PATCH /api/me/profilo` (username riservati/formato come alla registrazione, bio max 150, link solo http/https); foto profilo `PUT/DELETE /api/me/foto` (max 2 MB, JPEG 400 px senza EXIF, in `media/profili/`); eliminazione account `DELETE /api/me` con password: il database toglie tutto a cascata, i file e le sessioni si tolgono solo dopo il commit.
- **v0.7** (dal passo 7, Admin): tutto sotto `/api/admin/**` (solo ruolo ADMIN, ricontrollato dal database a ogni richiesta). Eventi: elenco di tutti (anche nascosti), nascondi/mostra (un evento nascosto sparisce da elenchi, ricerche e profili; lo vedono ancora organizzatore e admin), cancella (con i file). Utenti: elenco con ricerca (username, nome, email; `%` e `_` non fanno da jolly), sospendi/riattiva: sospendere chiude subito le sessioni (dopo il commit) e non vale per gli admin né per se stessi. Categorie: elenco completo, creazione (lo slug si ricava dal nome) e attiva/disattiva; non si cancellano. **Il primo admin si crea da database**: `UPDATE account SET ruolo = 'ADMIN' WHERE username = '...';`. Pannello nel frontend su `/admin` (link "Admin" visibile solo agli admin).
- **v0.8** (dal passo 8, Google): scelto Google Identity Services nel browser + verifica del token ID nel backend (`POST /api/auth/google`, niente reindirizzamenti lato server): più semplice per un sito React e senza segreto client. `GET /api/auth/google/config` dice al sito se c'è un ID cliente (`GOOGLE_CLIENT_ID`; vuoto = spento, 503). Un account che non ha finito la registrazione ha il permesso `INCOMPLETO` (non UTENTE/ADMIN): `ConfigurazioneSicurezza` gli lascia solo `GET /api/me`, `POST /api/me/completa-registrazione` e `DELETE /api/me`. Collegamento per email: se l'account esiste ed era non verificato, la password viene tolta e le sessioni chiuse. Eliminazione di chi non ha password: `{"conferma": "ELIMINA"}`. Setup in `docs/GOOGLE.md`. **Non provato con Google vero** (serve l'ID cliente): provati i test con Google finto e la pagina di completamento nel browser.
- **v0.9** (revisione di robustezza): limiti ai tentativi (login, registrazione, recupero password, eliminazione account, ricerca luoghi; risposta 429); le foto si raddrizzano secondo l'EXIF (libreria `metadata-extractor`), che poi sparisce: supera la nota di v0.4; la password del database sta in `.env` (vedi `.env.example`); test su `funder_test`; i codici email scaduti si cancellano ogni 6 ore; gli eventi di un account sospeso non sono più visibili; dal backend avviato nella cartella principale le foto finiscono comunque in `backend/media`.
