# Checkup delle funzionalità: cosa manca per dire "wow" — 22 dicembre 2026

Ho girato tutto il sito come lo userebbe una persona, da visitatore e da utente registrato, sul computer e sul telefono.

**In breve:** la base c'è tutta e funziona: cercare, filtrare, mappa, cuori, "Ci vado", iscrizioni, dashboard, profili da seguire.
Per dire "wow" mancano tre cose:
1. un motivo per **tornare** sul sito (oggi niente ti richiama: nessuna notifica, nessun "nuovo da chi segui");
2. la sensazione che **ci sia vita** (chi ci va, quanta gente, gli amici);
3. alcune parti che sono **rimaste indietro rispetto alla grafica** (il modulo per pubblicare, il profilo, la pagina evento sul telefono).

---

## 1. Funzioni che danno il "wow" (le più importanti)

### 1.1 Avvisi: il motivo per tornare ⭐⭐⭐
Oggi seguire un profilo serve solo a vedere la riga "Dai profili che segui" in home. Nessuno ti avvisa di niente.
- **Email "nuovo evento da chi segui"**: quando un profilo che segui pubblica, ti arriva una email (con la possibilità di disattivarla).
- **Promemoria il giorno prima** per gli eventi a cui hai detto "Ci vado", hai messo il cuore o sei iscritto: "Domani alle 21: Jazz sui Navigli".
- **Riepilogo settimanale** (giovedì): "Questo weekend vicino a te" con 5 eventi scelti. È la funzione che riporta più gente su questi siti.
- Una **campanella** nell'intestazione con le novità (nuovo evento da chi segui, si è liberato un posto, l'evento è stato modificato o cancellato).
- **Avviso se un evento a cui vai cambia** (data, luogo) o viene cancellato. Oggi chi è iscritto non lo saprebbe.

### 1.2 Far vedere che c'è vita ⭐⭐⭐
- Sulle schede degli eventi: **"12 ci vanno"** al posto delle visite (le visite interessano chi organizza, non chi cerca).
- Sulla pagina evento: le **facce dei primi che ci vanno** ("Marta, Luca e altri 10 ci vanno"), per chi ha il profilo pubblico.
- Etichette che creano urgenza: **"Ultimi 5 posti"**, **"Tutto esaurito"**, **"Nuovo"**, **"Molto richiesto"**.
- In home, una riga **"I più popolari questa settimana"**.

### 1.3 Home più "viva" e personale ⭐⭐
- **Eventi raggruppati per giorno** ("Stasera", "Domani", "Questo weekend", "Prossima settimana") invece di un unico elenco piatto: si capisce subito cosa fare e quando.
- **Distanza** sulle schede quando si cerca "vicino a me" ("a 1,2 km").
- Per chi ha fatto login: **"Per te"**, cioè eventi delle categorie che guardi di più o salvi con il cuore.
- **Una sola ricerca** invece di due: oggi c'è "Oppure scrivi una città" in alto e "Cerca per titolo o luogo" più sotto, e confondono. Meglio un'unica barra "Cosa e dove" in alto.
- I filtri per categoria compaiono **due volte** (barra in alto e bottoni sopra l'elenco): tenerne uno.

### 1.4 La pagina dell'evento ⭐⭐
- Sul telefono la **descrizione arriva dopo un lungo riquadro** (data, prezzo, sondaggio, calendario, condividi): chi apre l'evento vuole prima capire cos'è. Spostare la descrizione subito sotto il titolo.
- Sul telefono, un **pulsante fisso in basso** con l'azione principale ("Iscriviti", "Ci vado", "Biglietti") sempre a portata di pollice.
- **Galleria a tutto schermo** per le foto (oggi il clic apre il file nudo).
- **"Altri eventi di questo organizzatore"** oltre a "Ti potrebbero piacere".
- **Indicazioni stradali** con un tocco (Google Maps / Apple Maps), non solo "Vedi sulla mappa".
- Un **titolo della scheda del browser** per ogni pagina ("Jazz sui Navigli · FUNder"): oggi ogni scheda si chiama solo "FUNder", anche nella cronologia e nei preferiti.

### 1.5 Chi organizza ⭐⭐
- **Il modulo per pubblicare è la parte meno curata del sito**: riquadri con il bordo bianco "di serie", caselle di spunta del browser, il pulsante "Scegli file" grezzo, le categorie come elenco di spunte (mentre in home sono bottoni colorati). Proposta: rifarlo a **passi** (1. Cosa · 2. Quando e dove · 3. Foto · 4. Iscrizioni) con l'**anteprima della scheda** che si aggiorna mentre scrivi, e le foto trascinabili con l'anteprima.
- **Bozze**: salvare un evento e pubblicarlo dopo.
- **Messaggio agli iscritti** ("Ricordatevi l'ombrello", "Cambio di orario").
- **Check-in all'ingresso**: la lista degli iscritti da spuntare dal telefono la sera dell'evento.
- Pulsante **"Pubblica un evento" sempre visibile** per chi ha fatto login: oggi nel menu dell'account non c'è, si trova solo in "I miei eventi" o in fondo alla pagina.

### 1.6 Profili ⭐
- Il profilo è molto spoglio: aggiungere un'**immagine di copertina**, gli **eventi passati** ("Ha organizzato 24 eventi"), le **categorie** di cui si occupa, e i link social con le icone.
- Elenco cliccabile di **seguaci / seguiti**.
- Nel menu dell'account manca **"Il mio profilo"**.
- Un **QR code del profilo o dell'evento** da stampare e attaccare in vetrina o sul volantino (porta gente dal mondo reale al sito: per chi organizza è un "wow").

---

## 2. Rifiniture (piccole, ma si notano)

- **Pagine vuote** più invitanti: "Non hai ancora preferiti" con un suggerimento e un pulsante, "Nessun evento con questi filtri: prova a togliere il prezzo".
- **Scheletri di caricamento** (rettangoli grigi animati) invece di testo "Caricamento…", dove non ci sono già.
- **Animazione del cuore** quando lo premi, e un piccolo messaggio "Salvato nei preferiti".
- **Condividi** con anteprima: l'immagine dell'evento nella condivisione c'è già tramite `/condividi`; aggiungere "Copia link" visibile anche sulla scheda.
- **Installabile sul telefono (PWA)**: icona sulla schermata home, apertura a tutto schermo. Costa poco e sembra un'app vera.
- Su telefono, l'intestazione ha tema + Accedi + Registrati stretti: si può spostare il tema nel menu.
- Eventi di prova rimasti nel database ("Evento di test", "Test 2"): da togliere prima di andare online.

---

## 3. Funzioni più grandi (per dopo)

- **Biglietti veri** (pagamento online con Stripe): grande valore, ma porta obblighi (fatture, rimborsi, commissioni).
- **Eventi da fonti esterne** (Ticketmaster, TicketOne, Comuni): riempiono il sito fin dal primo giorno. Già messo da parte da te.
- **Commenti o domande** sotto l'evento ("C'è parcheggio?"), con risposta dell'organizzatore.
- **Amici**: vedere a quali eventi vanno le persone che segui.
- **App** vera (dopo la PWA, solo se serve).

---

## La mia classifica: da dove partirei

| # | Cosa | Perché | Fatica |
|---|---|---|---|
| 1 | Modulo "Pubblica un evento" rifatto a passi con anteprima | È la porta d'ingresso dei contenuti: se pubblicare è bello, arrivano eventi | Media |
| 2 | Home a gruppi per giorno + una sola barra di ricerca + "12 ci vanno" sulle schede | La prima impressione di chiunque arrivi | Media |
| 3 | Avvisi via email (nuovo evento da chi segui, promemoria del giorno prima, evento cambiato) | Il motivo per tornare | Media |
| 4 | Pagina evento sul telefono (descrizione in alto, pulsante fisso, galleria, titolo della scheda) | Dove si decide se andare | Bassa |
| 5 | Profilo più ricco + QR code | Chi organizza lo condivide e porta gente | Bassa |
| 6 | PWA installabile | Effetto "app" con poco lavoro | Bassa |
| 7 | Campanella, riepilogo settimanale, "Per te" | Fidelizzazione, dopo i primi utenti | Alta |
