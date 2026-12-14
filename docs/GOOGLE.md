# Accesso con Google: come attivarlo

Il codice c'è già (passo 8), ma resta **spento** finché non gli dai un "ID cliente" di Google. Senza, il pulsante
"Continua con Google" non compare e tutto il resto funziona normalmente.

## 1. Creare l'ID cliente (una volta sola, gratis)

1. Vai su <https://console.cloud.google.com/> e crea un progetto (es. "FUNder").
2. **API e servizi → Schermata consenso OAuth**: tipo "Esterno", nome app "FUNder", la tua email come contatto.
   Aggiungi come utenti di prova gli account Google con cui vuoi provare (finché l'app è "in test").
3. **API e servizi → Credenziali → Crea credenziali → ID client OAuth** → tipo **Applicazione web**.
4. In **Origini JavaScript autorizzate** aggiungi `http://localhost:5173` (e in futuro l'indirizzo vero del sito).
   Gli "URI di reindirizzamento" non servono.
5. Copia l'**ID client** (finisce con `.apps.googleusercontent.com`). Il "segreto client" **non serve** e non va mai
   messo su git.

## 2. Dire a FUNder qual è

Avvia il backend con l'ID in una variabile d'ambiente (non scriverlo nei file del progetto):

```bash
cd backend
GOOGLE_CLIENT_ID=il-tuo-id.apps.googleusercontent.com ./mvnw spring-boot:run
```

Riapri il sito: nelle pagine Accedi e Registrati compare "Continua con Google".

## Come funziona

- Il sito mostra il pulsante di Google; Google restituisce un "biglietto" firmato (token ID) al browser.
- Il browser lo manda a `POST /api/auth/google`; il backend controlla firma, scadenza, emittente e che sia
  destinato proprio al nostro ID cliente. Poi apre la sessione di FUNder (come per il login normale).
- Primo accesso: l'account nasce **incompleto** (email già verificata da Google). Finché non sceglie username e
  data di nascita e non accetta i termini, può solo vedere chi è, finire la registrazione, uscire o eliminarsi.
- Se esiste già un account con la stessa email, Google viene collegato a quello (niente doppioni). Se quell'email
  non era mai stata confermata, la password dell'account vecchio viene tolta (poteva averla messa qualcun altro).
- Chi entra solo con Google non ha password: per averne una usa "Password dimenticata". Per eliminare l'account
  scrive la parola `ELIMINA`.
