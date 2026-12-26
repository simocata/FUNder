# Checkup prima di andare online — 22 dicembre 2026

Domanda: "se FUNder andasse online tra 10 minuti, cosa mancherebbe?"
Risposta breve: **il codice è sicuro, ma manca tutto quello che gli sta intorno.** Il sito oggi può girare solo sul Mac.

Come è stato fatto il controllo: lettura del codice del backend (login, permessi, foto, email, Google, limiti), del frontend, delle dipendenze (`npm audit`), delle impostazioni di GitHub, e prove pratiche sul backend acceso (intestazioni, cookie, pagine protette, limiti).

---

## Aggiornamento: cosa è stato sistemato nel codice (ramo `feature/pronto-per-online`)

| Punto | Stato |
|---|---|
| 1. Versione da server | ✅ profilo `prod`, `Dockerfile`, il backend serve anche il sito, guida in `docs/ONLINE.md`. **Resta da scegliere l'hosting.** |
| 2. Indirizzo vero dei visitatori | ✅ `server.forward-headers-strategy=native` nel profilo `prod`, cookie di sessione `Secure` |
| 6. Controlli automatici | ✅ GitHub Action (test backend, lint e build frontend, immagine Docker) (`dependabot.yml` poi tolto a dicembre 2026, su richiesta). **Resta da accendere su GitHub: protezione di `main`.** |
| 7. Geocodifica | ✅ c'era già un'attesa massima di 6 secondi; ora oltre 4 persone in fila si risponde subito "riprova". **Resta il fornitore di mappe per il traffico vero.** |
| 9. Intestazioni di sicurezza | ✅ Content-Security-Policy, Referrer-Policy, Permissions-Policy; HSTS in HTTPS. Lo script del tema è diventato un file (`public/tema.js`) per rispettare la CSP |
| 11. Foto | ✅ massimo 25 milioni di pixel, al massimo 2 foto elaborate insieme, nelle ripetizioni le foto si elaborano una volta sola |
| 14. Pagina bianca | ✅ pagina "Qualcosa è andato storto" con pulsante per ricaricare |
| 15. Dipendenze | ✅ `npm audit`: 0 problemi |
| 16. Username disponibile | ✅ limite di 120 controlli ogni 15 minuti per indirizzo |
| 21. Motori di ricerca | ✅ in parte: `robots.txt` e descrizione della pagina |

Restano (servono scelte o account tuoi): 3, 4, 5, 8, 10, 12, 13 e i punti 17–25.

---

## ✅ Cosa è già fatto bene (non va toccato)

- **Password** salvate con BCrypt; il login risponde con lo stesso tempo e lo stesso messaggio anche se l'account non esiste.
- **Sessioni** salvate nel database, cookie `HttpOnly` + `SameSite=Lax`, cambio del codice di sessione al login, tutte le sessioni chiuse quando si cambia password o si viene sospesi.
- **Ruolo e sospensione riletti dal database a ogni richiesta**: un admin a cui si toglie il ruolo lo perde subito.
- **Protezione CSRF** attiva (provato: una richiesta senza token riceve 403).
- **Permessi**: si modificano e cancellano solo i propri eventi, solo chi organizza vede gli iscritti, `/api/admin` è vietato agli utenti normali (provato: 401 senza login, 403 da utente).
- **Foto**: il tipo si legge dal contenuto, ogni foto viene ridisegnata da zero (spariscono GPS e dati nascosti), nomi casuali, niente `../` nei percorsi.
- **Link** di eventi e profili accettati solo se iniziano con `http://` o `https://` (niente `javascript:`).
- **Ricerca** al sicuro dalle SQL injection (parametri, `%` e `_` gestiti).
- **CSV degli iscritti** protetto dalle "formule" di Excel.
- **Link nelle email** usa e getta, salvati solo come impronta, scadenza 1 ora / 24 ore.
- **Errori** senza dettagli interni; actuator mostra solo `UP`.
- **Accesso con Google** controllato bene (firma, emittente, destinatario, email verificata).
- **Password nella storia di git**: una vecchia password del database di sviluppo era finita su GitHub. È stata cambiata a dicembre 2026, quindi quella che si legge nei vecchi commit non apre più niente.
- Circa 140 test automatici del backend che passano.

---

## 🔴 Bloccanti: senza questi non si va online

### 1. Non esiste una versione "da server"
Tutte le impostazioni puntano al Mac: database `localhost:5432`, posta `localhost:1025` (Mailpit), indirizzo del sito `http://localhost:5173`, mittente `noreply@funder.local`, foto in una cartella del disco.
Non c'è un hosting, un `Dockerfile`, un dominio, HTTPS, né un modo per costruire e servire il frontend insieme al backend.
**Serve:** scegliere dove ospitarlo (es. un VPS o una piattaforma come Render/Railway/Fly), un profilo `prod` con le impostazioni lette da variabili d'ambiente, HTTPS, e le foto su uno spazio esterno (es. S3 / Cloudflare R2) o su un disco che non si perde.

### 2. Dietro un server "di passaggio" (proxy) tutti sembrerebbero la stessa persona
Tutti i limiti anti-abuso usano `getRemoteAddr()` (`AuthController`, `GeocodificaController`, `AssistenzaController`, `EventoController`). Online, davanti al backend c'è quasi sempre un proxy: senza configurazione, **ogni visitatore ha lo stesso indirizzo**.
Conseguenze concrete:
- 30 login sbagliati in 15 minuti, anche di un solo malintenzionato, **bloccano il login a tutti**;
- dopo 5 registrazioni in un'ora **nessuno può più iscriversi**;
- il cookie di sessione non riceverebbe il segno `Secure`.

**Serve:** `server.forward-headers-strategy=native` (o `framework`) e un proxy fidato che scriva l'indirizzo vero.

### 3. Privacy e Termini sono pagine vuote
`Privacy.jsx` e `Termini.jsx` dicono "Questa pagina è in preparazione", ma la registrazione obbliga ad accettarle. Per il GDPR questo non basta.
**Serve un testo vero** con: chi è il titolare e come contattarlo, quali dati si raccolgono (email, data di nascita, foto, visite, iscrizioni), perché, per quanto tempo, a chi vanno (Google per l'accesso, OpenStreetMap per le mappe, Nominatim/Photon per gli indirizzi, il servizio email, l'hosting), i diritti (accesso, cancellazione, ...).
Va detto anche che **chi organizza riceve email e nome degli iscritti** (CSV).
I Termini devono avere le regole sui contenuti e come si segnala un evento illegale (lo chiede il Digital Services Act europeo alle piattaforme che pubblicano contenuti degli utenti).
Consiglio: farli rivedere da un professionista o usare un generatore serio (iubenda e simili).

### 4. Le email non arriverebbero a nessuno
Oggi finiscono in Mailpit. Senza email vere **nessuno può confermare l'email, e chi non l'ha confermata non può pubblicare eventi.**
**Serve:** un servizio di invio (Brevo, Postmark, Amazon SES, Resend...), un dominio con SPF, DKIM e DMARC impostati (altrimenti si finisce nello spam), e un mittente vero.

### 5. Nessun backup
Se il server si rompe si perdono account, eventi e foto.
**Serve:** backup automatici giornalieri del database (molti hosting li offrono) e delle foto, e almeno una prova di ripristino.

### 6. GitHub: chiunque può rompere `main`, nessun controllo automatico
- Il repository è **pubblico** (va bene se lo vuoi, ma ricordalo: chiunque legge il codice).
- `main` **non è protetto**: un push sbagliato andrebbe dritto online.
- Non c'è CI: i test non girano da soli quando si apre una PR.
- Gli avvisi di sicurezza sulle dipendenze (Dependabot) sono **spenti**.

**Serve:** proteggere `main` (solo tramite PR con test verdi), una GitHub Action che lancia `./mvnw test`, `npm run lint` e `npm run build`, e accendere Dependabot.

---

## 🟠 Importanti: da fare subito dopo (prima settimana)

### 7. Ricerca degli indirizzi: facile da bloccare e fuori dalle regole di Nominatim
`GeocoderNominatim` fa **una richiesta alla volta per tutto il sito** con una pausa di 1,1 secondi, tenendo occupato il "cameriere" del server mentre aspetta (al massimo 6 secondi). Con molte richieste insieme, anche fatte apposta, tanti camerieri restano fermi ad aspettare. L'indirizzo `/api/geocodifica` è pubblico.
In più le regole d'uso di Nominatim e dei riquadri della mappa di `tile.openstreetmap.org` **vietano l'uso intenso da parte di un sito**: con un po' di traffico si viene bloccati.
**Serve:** un fornitore di mappe e indirizzi con un piano adatto (MapTiler, Stadia Maps, Geoapify, ... hanno piani gratuiti), oppure pubblico solo per chi ha fatto login + timeout sull'attesa.

### 8. Nessun limite generale di richieste
I limiti esistono solo su login, registrazione, ecc. Nessuno impedisce di chiedere migliaia di volte al secondo ricerca, mappa o foto.
**Serve:** un "filtro" davanti al sito (es. Cloudflare, gratuito) con limite di richieste e protezione dagli attacchi.

### 9. Mancano alcune intestazioni di sicurezza
Provato sul backend: ci sono `X-Frame-Options`, `X-Content-Type-Options` e `Cache-Control`; **mancano** `Content-Security-Policy` (la difesa più forte se un giorno entrasse codice malevolo nella pagina), `Strict-Transport-Security` (obbliga HTTPS), `Referrer-Policy` e `Permissions-Policy`.
**Serve:** aggiungerle (sul backend e/o sul server che serve il frontend). Lo script del tema in `index.html` va tenuto presente nella CSP.

### 10. L'account admin è protetto solo dalla password
Chi indovina o ruba la password dell'admin può sospendere utenti e cancellare eventi; la sessione dura 30 giorni.
**Serve:** password lunga e unica subito; poi secondo fattore (codice da app) per gli admin, oppure accesso admin solo con Google, e sessione admin più corta.

### 11. Le foto possono riempire la memoria del server
Ogni foto può arrivare a 50 milioni di pixel: aperta in memoria pesa circa 200 MB. Qualche caricamento nello stesso momento su un server piccolo (1–2 GB) può farlo cadere.
In più un evento ripetuto 12 volte rielabora le stesse foto 13 volte.
**Serve:** limite di pixel più basso (es. 25 milioni) e/o un numero massimo di foto elaborate insieme; elaborare le foto una volta sola per le ripetizioni.

### 12. I limiti anti-abuso si azzerano a ogni riavvio
Il "buttafuori" (`Limitatore`) tiene i conteggi in memoria: un riavvio li cancella e con due server non funzionerebbe. Per l'inizio con un solo server va bene; da ricordare se si cresce.

### 13. Nessuno ti avvisa se qualcosa si rompe
Nessun servizio che raccoglie gli errori (es. Sentry, gratuito), nessun controllo "il sito è acceso?" (es. UptimeRobot), log solo sul terminale.
**Serve:** almeno Sentry (backend e frontend) e un controllo di raggiungibilità su `/actuator/health`.

### 14. Una pagina che va in errore diventa bianca
Il frontend non ha un "paracadute" (error boundary): se un componente va in errore, l'utente vede una pagina vuota invece di "Qualcosa è andato storto, ricarica".

### 15. Dipendenze da aggiornare
`npm audit`: **0 problemi in quello che va online**, ma 13 negli strumenti di sviluppo (2 critici in Vite, solo sul computer di chi sviluppa). Si sistemano con `npm audit fix`. Per il backend non c'è nessun controllo automatico: lo farebbe Dependabot (punto 6).

---

## 🟡 Da pianificare (non bloccano, ma un prodotto solido li ha)

16. **La registrazione rivela se un'email è iscritta** ("Esiste già un account con questa email"), mentre "password dimenticata" non lo rivela. È una scelta comune, ma va decisa. Il controllo "username disponibile" non ha limiti (40 richieste di fila tutte accettate); gli username sono comunque pubblici, quindi rischio basso.
17. **Il cookie di sessione sparisce chiudendo il browser**: il server ricorda la sessione 30 giorni, ma il cookie non ha durata. Decidere se si vuole un vero "resta collegato".
18. **Mancano "cambia password" e "cambia email"** da collegati, e l'esportazione dei propri dati (diritto GDPR: all'inizio si può gestire via email, ma va scritto nella privacy).
19. **Password**: minimo 8 caratteri e nessun controllo sulle password già rubate in passato (si può usare il servizio gratuito "Have I Been Pwned").
20. **Contenuti e moderazione**: gli eventi vanno online subito. C'è il tasto "Segnala", ma servono: tempi di risposta, una mail di contatto pubblica, una risposta motivata a chi viene sospeso (DSA).
21. **Google e motori di ricerca**: il sito è una "single page app", quindi le pagine degli eventi si indicizzano male. Mancano `robots.txt`, `sitemap.xml` e i titoli per pagina. La pagina `/condividi` aiuta solo per le anteprime social.
22. **Test**: nessun test del frontend e nessun test "end to end" (un robot che clicca il sito come una persona).
23. **Ricerca per parola** senza indice dedicato (`pg_trgm`): con pochi eventi va benissimo, con decine di migliaia rallenta.
24. **Non verificato ancora**: tema chiaro, uso solo da tastiera, pagina Admin su telefono, email reali.
25. **Aspetti da PM**: dominio e nome (marchio libero?), pagina "chi siamo" e contatti, eventuale partita IVA se ci sono guadagni, una pagina di stato, un piano per i primi utenti (le città da cui partire, come riempire il sito di eventi il primo giorno).

---

## Ordine consigliato

1. **Si può fare subito nel codice** (poche ore): punti 2, 9, 14, 15, configurazione `prod` del punto 1, limite foto del punto 11, timeout della geocodifica del punto 7, GitHub Action e Dependabot del punto 6.
2. **Richiede una tua scelta o un account esterno**: hosting e dominio (1), servizio email (4), backup (5), fornitore mappe (7), Cloudflare (8), Sentry (13).
3. **Richiede testi**: Privacy e Termini (3), regole sui contenuti (20).
