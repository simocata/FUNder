# FUNder — Report finale (revisione di robustezza, 21 dicembre 2026)

## 1. Obiettivo iniziale

Lavorare in autonomia per **rendere solido quello che c'è già** (passi 1–8, versione v0.2), senza aggiungere funzioni nuove:

- rivedere sicurezza e correttezza dei passi 4–8 e correggere i difetti;
- mettere un limite ai tentativi di login e registrazione;
- raddrizzare le foto del telefono;
- separare il database dei test da quello di sviluppo;
- togliere la password del database dal codice e pulire i codici email scaduti;
- provare il sito nel browser;
- sistemare la guida PDF e aggiungerla al progetto;
- commit su un ramo `feature/…` e **una sola Pull Request verso `develop`**, senza toccare `main`.

## 2. Lavoro svolto

Ramo: `feature/robustezza` (partito da `develop`).

1. **Revisione** del codice di eventi, foto, account, profili, admin, Google, geocodifica, sicurezza e delle pagine del sito.
2. **Correzione** dei difetti trovati (elenco nella sezione 4).
3. **Limiti ai tentativi**, con risposta "429 – troppi tentativi":

   | Azione | Limite |
   |---|---|
   | Login sbagliato (stesso indirizzo e stesso account) | 5 in 15 minuti |
   | Login sbagliato (stesso indirizzo, qualsiasi account) | 30 in 15 minuti |
   | Account creati dallo stesso indirizzo | 5 all'ora (30 tentativi) |
   | "Password dimenticata" | 3 all'ora per email, 10 per indirizzo |
   | Password sbagliata eliminando l'account | 5 in 15 minuti |
   | Ricerca di luoghi sulla mappa | 30 al minuto |

4. **Foto del telefono** raddrizzate secondo i dati EXIF, che poi vengono cancellati come prima.
5. **Database `funder_test`** per i test, creato automaticamente.
6. **Password** nel file `.env` (non va su git) e **pulizia** dei codici scaduti ogni 6 ore.
7. **Prova nel browser** con due account di prova, poi eliminati.
8. **Documenti**: README, architettura, guida PDF.

## 3. File modificati

Nessun file è stato eliminato.

### Creati

| File | A cosa serve |
|---|---|
| `REPORT_FINALE.md` | Questo report |
| `.env.example` | Modello del file con la password (`.env` è stato creato sul tuo Mac e non va su git) |
| `backend/…/sicurezza/Limitatore.java` | Conta i tentativi e li blocca |
| `backend/…/comune/ConfigurazioneTesti.java` | Toglie dai testi un carattere invisibile che il database rifiuta |
| `backend/src/test/…/CreaDatabaseDiProva.java` + `META-INF/spring.factories` | Crea `funder_test` prima dei test |
| `backend/src/test/resources/config/application.properties` | Impostazioni valide solo per i test |
| `LimitiTest`, `OrientamentoFotoTest`, `ArchivioDiscoTest`, `PuliziaCodiciTest`, `RevisioneTest` | 19 test nuovi |
| `docs/GUIDA_FUNder.pdf` | La guida (24 pagine), aggiornata |

### Modificati

| File | Cosa cambia |
|---|---|
| `docker-compose.yml`, `application.properties` | Password letta da `.env` |
| `backend/pom.xml` | Libreria `metadata-extractor` (gratuita e molto usata) per leggere l'EXIF |
| `BackendApplication.java` | Attivate le pulizie periodiche; tolto l'utente finto di Spring che stampava una password nel log |
| `AuthController`, `ProfiloController`, `GeocodificaController` | Limiti ai tentativi |
| `TokenEmailService`, `TokenEmailRepository` | Pulizia dei codici scaduti |
| `EventoService`, `EventoRicerca`, `EventoRicercaVicina`, `Pagina`, `AdminService` | Correzioni sugli eventi e sui numeri di pagina |
| `GestoreErrori` | Un dato rifiutato dal database non è più "errore del server" |
| `ElaboratoreImmagini`, `ArchivioDisco`, `ConfigurazioneMedia` | Orientamento e cartella delle foto |
| `GeocoderNominatim` | Una ricerca lenta non blocca più tutte le altre |
| `ServizioEmail` | L'indirizzo email non finisce più nel log degli errori |
| `client.js`, `AutenticazioneProvider.jsx` | Se la sessione finisce, il sito se ne accorge |
| `Impostazioni`, `Profilo`, `Admin`, `ModuloEvento`, `date.js` | Piccole correzioni del sito |
| `README.md`, `docs/ARCHITETTURA.md` | Istruzioni e decisioni aggiornate |

## 4. Miglioramenti apportati

Difetti corretti, in ordine di importanza:

1. **Gli eventi di un account sospeso restavano visibili** in elenco, ricerca e dettaglio. Ora spariscono (tornano se l'account viene riattivato).
2. **Chiunque poteva provare password all'infinito** e riempire di email di recupero la casella di un altro.
3. **Il limite di 20 eventi si aggirava** spostando nel futuro un evento già finito.
4. **Numeri o date assurdi** nell'indirizzo (pagina enorme, coordinate "non un numero", anno 999999999) potevano mandare in errore il server.
5. **Al primissimo avvio le foto non si vedevano** finché non si riavviava (la cartella non esisteva ancora). Trovato leggendo il codice.
6. **Avviando il backend dalla cartella principale** (IntelliJ) le foto finivano in un'altra cartella.
7. **Sessione scaduta**: il sito continuava a mostrarti come collegato.
8. Modulo evento: non avvisa più di confermare l'email se l'hai già confermata in un'altra scheda.
9. "Stasera" dopo mezzanotte non include più tutta la serata successiva; nel profilo si riparte da pagina 1 cambiando persona; nel pannello admin gli elenchi si aggiornano dopo una sospensione.

## 5. Problemi incontrati e soluzioni

| Problema | Soluzione |
|---|---|
| Docker era spento | Avviato e riaccesi i due contenitori |
| Il carattere invisibile dava un messaggio sbagliato ("username già preso") | Viene tolto all'ingresso, con un test |
| I limiti avrebbero bloccato i test, che fanno molti accessi di fila | Spenti nei test normali e provati a parte (`LimitiTest`) |
| Dopo l'eliminazione dell'account si finiva sulla pagina di accesso invece che sulla home | La pagina ora si ricarica sulla home |
| Il sorgente della guida PDF non c'era più | Recuperato dalla cronologia della sessione |

## 6. Verifiche effettuate

| Verifica | Risultato |
|---|---|
| Test del backend (`./mvnw clean test`) | **122 su 122 superati** (erano 103) |
| Controllo e compilazione del sito (`npm run lint`, `npm run build`) | Nessun errore |
| `docker compose config` con il file `.env` | Valido |
| Backend avviato dalla cartella principale | Parte, legge `.env`, non crea `media/` fuori posto |
| Browser: registrazione, conferma email, pubblicazione con foto "da telefono" | Riuscite; la foto appare raddrizzata |
| Browser: sessione chiusa dal database | Il sito porta alla pagina di accesso |
| Browser: eliminazione account (password sbagliata, poi giusta) | Riuscita; con il secondo account di prova si torna alla home |
| Browser: home a larghezza telefono | Ben impaginata |
| Database di sviluppo alla fine | Solo il tuo account `username1`, nessun evento |
| Guida PDF | Rigenerata; ho controllato a vista solo le pagine sull'accensione |

I limiti ai tentativi sono provati dai test automatici, non a mano nel browser.

## 7. Attività non completate

| Attività | Motivo |
|---|---|
| "Continua con Google" dal vivo | Manca l'ID cliente di Google; è provato solo dai test |
| Unire la Pull Request | La decisione è tua; `main` non è stato toccato |
| Controllo visivo di tutte le 24 pagine della guida | Sul Mac manca lo strumento per trasformarle in immagini |
| Vecchia password nella cronologia git | `funder_password` resta nei commit passati. È solo quella del database sul tuo Mac; **online ne va usata una diversa** |

Limiti noti della soluzione:

- i conteggi dei tentativi stanno in memoria: si azzerano riavviando il backend e valgono per un solo server;
- in sviluppo tutti arrivano dallo stesso indirizzo (passano da Vite); online va configurato il proxy perché il backend veda l'indirizzo vero, altrimenti i limiti valgono per tutti insieme.

## 8. Prossimi passi consigliati

1. **Unire la Pull Request** in `develop`.
2. In IntelliJ: **ricaricare Maven** (c'è una libreria nuova) e riavviare il backend.
3. Fare il giro dei percorsi della guida e annotare cosa non convince.
4. Unire `develop` in `main` e mettere l'etichetta `v0.3`.
5. Prima di andare online: testi veri di privacy e termini, hosting con HTTPS, casella email vera, impostazione del proxy.
