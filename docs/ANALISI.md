# FUNder — Documento di analisi

> Questo documento descrive **cosa** deve fare FUNder, non **come** è fatto.
> È la nostra mappa: quando dobbiamo decidere se una cosa va fatta ora o dopo, si guarda qui.
> Si aggiorna ogni volta che prendiamo una nuova decisione. Ultimo aggiornamento: 23 dicembre 2026 (v0.7 del sito).

---

## 1. Lo scopo

**Il problema:** un gruppo di amici si chiede "cosa facciamo stasera?". Escono varie proposte, ma non esiste un posto unico dove vedere tutto quello che si può fare in zona.

**La soluzione:** FUNder è una **vetrina** che raccoglie gli eventi della zona (musica, cibo, sport, cultura…). Una persona o un gruppo può scoprire cosa fare e decidere in fretta. Chi organizza qualcosa (un locale, un'associazione, una parrocchia, un gruppo di amici) lo pubblica per farsi trovare.

---

## 2. Gli utenti

Esistono solo **due tipi di account**: **utente** e **amministratore**. Chi non ha un account è un **visitatore**.

| Ruolo | Chi è | Cosa fa |
|---|---|---|
| **Visitatore** | Chiunque apra il sito, senza account | Guarda e cerca gli eventi |
| **Utente** | Chiunque si registri: una persona, ma anche chi rappresenta un locale, un'associazione o una parrocchia | Guarda gli eventi e, se vuole, pubblica i propri |
| **Amministratore** | Il gestore di FUNder | Tiene l'app pulita: può nascondere e cancellare eventi, sospendere utenti |

**Un solo tipo di account, come su Instagram.** Non c'è un ruolo "organizzatore" né una distinzione tra persona ed ente: qualsiasi utente può pubblicare eventi. In pubblico si vede solo il **profilo** (username, nome, foto, bio). Email e data di nascita restano sempre private.

> **Esempio:** Simone Catalano gestisce gli eventi della Pro Loco. Si registra con username `prolocomilano` e nel profilo scrive come nome "Pro Loco di Milano".
> Chi lo segue vede solo "Pro Loco di Milano" (@prolocomilano). Che dietro ci sia Simone non lo sa nessuno, tranne l'admin.
> Se vuole anche un profilo personale, crea un secondo account con un'altra email (es. `simocata`, nome "Simone Catalano").
> Con il **cambio account** (come su Instagram) entra con tutti e due nello stesso browser e passa dall'uno all'altro dal menu, senza riscrivere la password.

### Registrazione

| Campo | Obbligatorio | Visibile in pubblico |
|---|---|---|
| Email | Sì | Mai |
| Password | Sì (min. 8 caratteri) | Mai (salvata cifrata) |
| Username | Sì | Sempre |
| Data di nascita | Sì | Mai |
| Accetto termini e privacy | Sì (casella) | — |

- **In alternativa, "Continua con Google":** al primo accesso Google fornisce l'email (già verificata), poi la persona completa la registrazione scegliendo username, data di nascita e accettando termini e privacy. Chi entra con Google non ha bisogno di una password; se ne vuole una, usa "password dimenticata". Se l'email Google appartiene già a un account FUNder, Google viene collegato a quell'account (niente doppioni).
- **Data di nascita:** serve solo a rifiutare chi ha **meno di 14 anni** (età minima in Italia per dare da soli il consenso al trattamento dei dati, GDPR). In futuro potrà servire per gli eventi 18+. Per un ente, la inserisce la persona che lo gestisce.
- **Username:**
  - da 3 a 30 caratteri: lettere minuscole, numeri, punto e trattino basso (`simo.cata`, `proloco_milano`), con almeno una lettera o un numero;
  - unico (se esiste `simocata`, non può esistere `SimoCata`);
  - si può cambiare dalle impostazioni, al massimo 3 volte al mese. I vecchi link (e i QR già stampati) portano al profilo nuovo, e per 90 giorni il vecchio nome non lo può prendere nessun altro;
  - alcuni nomi sono **riservati**: le parole del sito (`eventi`, `accedi`, …) e tutto ciò che fa pensare a chi gestisce FUNder (`admin`, `staff`, `funder.assistenza`, …), anche scritto con punti, numeri o lettere che si somigliano.

### Profilo (tutto facoltativo, tutto pubblico)

| Campo | Note |
|---|---|
| Nome | Testo libero: "Simone Catalano", "Pro Loco di Milano". Se è vuoto si mostra solo lo username. Non può far pensare a chi gestisce il sito ("FUNder Assistenza") |
| Foto profilo | Una sola, max 2 MB |
| Bio | Breve descrizione, max 150 caratteri |
| Link | Uno solo (sito, Instagram, …) |

Telefono e genere **non** vengono chiesti: oggi non hanno uno scopo.

---

## 3. Prima versione (MVP)

### Visitatore (non registrato)
- Vede l'elenco degli eventi.
- Filtra per:
  - **categoria** (Mangiare, Bere, Musica, Sport, Cultura, …)
  - **distanza** dalla sua posizione
  - **prezzo** (gratis / fino a X €)
  - **quando**: "stasera", "questo weekend", oppure giorni scelti da lui
- Apre il dettaglio di un evento.
- Cerca con **una sola barra "Cosa + Dove"**: in "Dove" compaiono i luoghi suggeriti mentre scrive e c'è "Usa la tua posizione".
- Vede la mappa degli eventi, gli eventi raggruppati per giorno e la riga "I più popolari" (cuori, "Ci vado", iscritti e visite dei prossimi 7 giorni; compare solo se qualche evento ha abbastanza punti).
- Scrive all'**assistenza** con un modulo (risponde l'admin).
- Può installare il sito sul telefono come un'app (PWA).
- Può leggere l'informativa privacy e i termini d'uso (pagine pubbliche, richiamate dalla casella "Accetto termini e privacy").

### Utente
- Si registra con **email, password, username, data di nascita** (vedi sezione 2), **oppure con Google** completando poi username e data di nascita.
- Conferma l'email tramite un link ricevuto per posta (non serve con Google: l'email è già verificata).
- Fa login **con email oppure username**, **oppure con Google**, e logout.
- **Password dimenticata?** Riceve via email un link per crearne una nuova.
- Modifica il proprio profilo (nome, foto, bio, link, username).
- **Elimina il proprio account** (diritto alla cancellazione dei dati, GDPR).
- Fa tutto quello che fa il visitatore.
- Crea, modifica e cancella i **propri** eventi (solo dopo aver confermato l'email). Un evento finito a cui andava qualcuno si cancella solo dopo i 30 giorni in cui si possono scrivere le recensioni.
- **Segue** altri profili:
  - ogni utente ha una pagina pubblica `/@username` con nome, foto, bio e i suoi eventi (la vedono anche i visitatori);
  - pulsante **Segui / Non seguire più** (solo per chi è registrato);
  - nella home, una sezione **"Dai profili che segui"** con i loro prossimi eventi;
  - con la **campanella 🔔 del profilo** accesa riceve un avviso a ogni nuovo evento di quel profilo (seguire da solo non manda avvisi);
  - elenco cliccabile di seguaci e seguiti, eventi passati del profilo, immagine di **copertina**.
- Mette il **cuore** agli eventi (pagina "Preferiti") e vede la riga **"Per te"**, scelta in base ai suoi gusti.
- Vede **"Marta ci va"** sulle schede e sulle pagine degli eventi a cui vanno le persone che segue (solo chi ha scelto di farsi vedere).
- Accende la **campanella 🔔 di un evento** ("Avvisami se cambia"): si accende da sola con il cuore o "Ci vado"/"Forse", e si può spegnere.
- Risponde **"Ci vado / Forse / No"** agli eventi che lo chiedono; se lo sceglie nelle impostazioni, la sua faccia compare tra "chi ci va".
- Si **iscrive** agli eventi con iscrizione (anche per più persone, fino a 10); se i posti sono finiti va in lista d'attesa e sale da solo quando qualcuno si cancella.
- **Segnala** un evento sbagliato o offensivo.
- Riceve gli **avvisi** (campanella sul sito ed email, ognuna si può spegnere): nuovo evento dai profili con la 🔔 accesa, evento con la 🔔 accesa cambiato o cancellato (gli iscritti sempre), promemoria il giorno prima, riepilogo del weekend il giovedì, messaggi di chi organizza. Quelli ravvicinati si riuniscono: chi pubblica cinque eventi di fila, o corregge cinque volte lo stesso, manda un avviso solo.
- **Cambio account:** entra con più account nello stesso browser (massimo 5) e passa dall'uno all'altro dal menu.
- Chi organizza, in più:
  - ripete un evento ogni settimana (fino a 12 volte) pubblicandolo una volta sola;
  - apre le iscrizioni con un numero di posti, scarica l'elenco (CSV) e **spunta i presenti** all'ingresso;
  - scrive a iscritti e a chi ha detto "Ci vado" (massimo 5 messaggi al giorno per evento);
  - vede le **statistiche** dei suoi eventi (visite, cuori, "Ci vado");
  - il modulo per pubblicare salva una **bozza** nel browser.

### Amministratore
- Vede tutti gli eventi e tutti gli account.
- Nasconde o cancella un evento.
- Sospende un utente.
- Gestisce l'elenco delle categorie.
- Dà la **spunta "verificato"** ai profili di enti e attività reali.
- Legge le **segnalazioni** e i messaggi all'assistenza, e risponde.
- Vede la dashboard con i numeri del sito (utenti, eventi, visite).
- **L'account admin non si crea dal sito**: viene creato direttamente nel database, così nessuno può registrarsi come admin.

### Regole per tenere l'app pulita (senza controllare tutto a mano)
Visto che chiunque può pubblicare, queste regole sono importanti:
- Email verificata prima di poter pubblicare, iscriversi, dire "Ci vado", commentare e recensire. Seguire e mettere il cuore si può subito.
- Categorie scelte da una lista fissa, non inventate.
- Campi con un formato preciso (data, prezzo numerico, titolo fino a 100 caratteri, descrizione fino a 2000).
- Niente eventi con data nel passato.
- Un numero massimo di eventi attivi per utente (20).
- Niente doppioni: lo stesso evento (titolo, luogo e ora) non si pubblica due volte, e lo stesso commento non si ripete entro 10 minuti.
- Un limite all'ora per pubblicare, modificare e cambiare foto, e un limite al giorno per le email verso un indirizzo non confermato.
- Dai testi si tolgono i caratteri invisibili (un titolo si poteva leggere al contrario).
- Gli eventi vengono pubblicati subito; l'admin interviene dopo, se serve.

---

## 4. Rimandato a dopo (roadmap)

Idee già decise ma **fuori dalla prima versione**. Già fatte e quindi tolte da qui: preferiti, iscrizioni ("prenotazioni"), avvisi, seguaci e seguiti, spunta "verificato", tasto "Segnala", sito installabile.

- **Voti** agli eventi.
- **Biglietti a pagamento** (es. Stripe): porta obblighi (fatture, rimborsi, commissioni).
- **Eventi da fonti esterne** (Ticketmaster, TicketOne, Comuni), messi da parte.
- **Commenti o domande** sotto l'evento, con risposta di chi organizza.
- **Amici**: vedere a quali eventi vanno le persone che segui.
- **Blocco degli eventi 18+** per i minorenni nelle funzioni da registrati (es. prenotazione). Nella v1 un eventuale "18+" è solo un'informazione: la data di nascita è auto-dichiarata e i visitatori vedono tutto comunque.
- **Pagine con più gestori** (stile Pagine di Facebook): più persone, ognuna con il proprio login, gestiscono lo stesso profilo di un ente.
- **Lobby di gruppo**: gli amici entrano in una stanza, fanno swipe a destra (mi piace) o a sinistra (non mi piace) sugli eventi, e l'app mostra quelli che piacciono a tutti.
- **Sondaggi** creati da chi organizza, interni all'app, per sondare il terreno.
- **Sponsorizzazioni a pagamento**: chi paga appare più in alto.
- **Fiducia progressiva**: i primi eventi di un nuovo utente vanno approvati, poi diventa automatico.
- **Posti fissi** (locali sempre aperti, non legati a una data).
- **App vera** (Capacitor oppure React Native), solo se servirà: intanto il sito si installa come PWA.
- **"Accedi con Apple"**: da aggiungere insieme all'app per iPhone, perché Apple lo richiede alle app che offrono il login con Google.

---

## 5. Il modello dei dati

```
 ACCESSO ESTERNO (es. Google)
   fornitore (GOOGLE), codice dell'utente presso il fornitore
      ▲
      │ un account può avere 0 o più accessi esterni
      │
 ACCOUNT
   email, password (cifrata, facoltativa se entra con Google),
   username (unico), data di nascita,
   nome, foto profilo, copertina, bio, link          ← facoltativi
   ruolo: UTENTE / ADMIN, email verificata, sospeso, verificato (spunta),
   registrazione completata, scelte sugli avvisi, mostra partecipazioni
      │                                │
      │ crea MOLTI eventi              │ segue MOLTI account
      │ (anche zero)                   │ (molti a molti)
      │                                ▼
      │                             SEGUE
      │                               chi segue → chi è seguito, da quando
      ▼
 EVENTO
   titolo, descrizione, inizio, fine (facoltativa),
   luogo, indirizzo, latitudine, longitudine,
   prezzo (0 = gratis), link esterno (facoltativo), visibile sì/no,
   chiede "Ci vado" sì/no, iscrizioni aperte sì/no, posti massimi
      │                         │
      │ da 1 a 3 foto           │ da 1 a 3 categorie (molti a molti)
      ▼                         ▼
 FOTO                        CATEGORIA
   percorso del file            nome, attiva sì/no

 Tra un ACCOUNT e un EVENTO (una riga per coppia):
   PREFERITO        il cuore
   PARTECIPAZIONE   "Ci vado" / "Forse" / "No"
   ISCRIZIONE       quante persone, in lista d'attesa, presente sì/no
   SEGNALAZIONE     motivo, dettagli, risolta sì/no

 Altro:
   NOTIFICA              gli avvisi della campanella di un account
   VISITA PER GIORNO     quante visite ha avuto un evento in un giorno
   MESSAGGIO ASSISTENZA  email, oggetto, testo, risposta dell'admin
   USERNAME LASCIATO     un vecchio username, di chi era e da quando
```

**Note:**
- **Un solo tipo di account con un ruolo**: il login è uguale per tutti, il ruolo (UTENTE o ADMIN) decide cosa si può fare.
- **Niente profilo "esercente" e niente distinzione persona/ente**: chi organizza è un utente come gli altri e si presenta con username e nome del profilo.
- **Dati privati vs pubblici**: email e data di nascita non sono mai visibili; username, nome, foto, bio e link sì.
- **Le foto non vanno nel database**: si salvano come file, nel database c'è solo il percorso. Massimo 5 MB ciascuna, da 1 a 3 per evento.
- **Le password non si salvano mai in chiaro**: vengono cifrate in modo irreversibile (hash).
- **Niente partita IVA**, così anche associazioni, parrocchie e privati possono pubblicare.
- **Le visite si contano senza sapere chi è**: si salva solo il totale del giorno per evento.
- **Il cambio account non è un dato nel database**: l'elenco degli account collegati vive solo nella sessione del browser.
- **Niente telefono, genere o SMS**: si verifica solo l'email (gratis), ed è l'unico recapito. Meno dati personali da custodire.

---

## 6. Dove si usa

- **v1:** sito web **responsive**, cioè fatto bene sia da computer sia da telefono.
- **Dopo:** app installabile. Il backend resta lo stesso, perché parla tramite API.
- **Zona:** ovunque, fin da subito. Per questo ogni evento ha le coordinate e la ricerca per distanza è centrale.

---

## 7. Punti aperti

- ~~**Calcolo delle coordinate dall'indirizzo**~~ **Deciso:** OpenStreetMap/Nominatim, con una puntina sulla mappa che chi pubblica può spostare per correggere la posizione (vedi `ARCHITETTURA.md`, sezione 5).
- ~~**Due database o uno?**~~ **Deciso:** solo PostgreSQL (vedi `ARCHITETTURA.md`, sezione 1).

---

## Storico delle decisioni

- **v0.1:** quattro ruoli (visitatore, utente, esercente, admin), con partita IVA e verifica via SMS.
- **v0.2:** tolte partita IVA e verifica via SMS; si verifica solo l'email.
- **v0.3:** tolto il ruolo esercente. Restano due tipi di account (utente e admin): ogni utente può pubblicare eventi e si presenta con il nome pubblico. Tolto anche il telefono.
- **v0.4:** modello "tipo Instagram". Registrazione con email, password, username e data di nascita (privata, minimo 14 anni). Profilo facoltativo con un solo campo "Nome" a testo libero, foto, bio e link. Tolti nome/cognome separati e nome pubblico. Aggiunti nella v1: seguire i profili, pagina pubblica `/@username`, login con email o username, password dimenticata, eliminazione dell'account. Valutata e scartata la distinzione "profilo personale / ente".
- **v0.5** (dalla fase di architettura): aggiunto nella v1 l'accesso con Google, con completamento di username e data di nascita al primo accesso. Password facoltativa per chi entra con Google. "Accedi con Apple" rimandato all'app per iPhone.
- **v0.6** (dicembre 2026, dopo la prima versione): entrati nella v1 preferiti, visite, tasto "Segnala", assistenza, spunta "verificato", "Ci vado", iscrizioni con lista d'attesa e check-in, eventi ripetuti ogni settimana, avvisi (campanella ed email), copertina, seguaci e seguiti, eventi passati, "Per te", "I più popolari", statistiche per chi organizza, sito installabile (PWA). Categorie per evento: al massimo 3.
- **v0.7** (23 dicembre 2026): cambio account stile Instagram (massimo 5 nello stesso browser); una sola barra "Cosa + Dove" con i luoghi suggeriti e "Usa la tua posizione".
- **v0.8** (23 dicembre 2026): campanella per profilo e per evento al posto degli avvisi automatici; "I più popolari" con un punteggio minimo (contano anche le visite); "ci vanno persone che segui"; un evento salvato col cuore resta in "Per te" fino al ricaricamento, e il messaggio porta ai Preferiti.
- **v0.9** (2 gennaio 2027): regole contro gli abusi. Nomi che sembrano lo staff vietati anche nel nome mostrato, vecchio username bloccato per 90 giorni, avvisi ravvicinati riuniti in uno, niente doppioni, email confermata anche per "Ci vado" e per i commenti, eventi finiti che si cancellano solo dopo le recensioni.
