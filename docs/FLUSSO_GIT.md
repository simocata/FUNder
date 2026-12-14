# FUNder — Come lavoriamo con git

> Le regole per usare i rami (branch), i commit e GitHub in questo progetto.
> Semplici apposta: servono a non perdere lavoro e a sapere sempre qual è la versione buona.

---

## 1. L'idea in una frase

**Non si lavora mai direttamente su `main` o `develop`.** Ogni pezzo di lavoro nasce in un ramo suo, e quando è finito e funziona viene unito a `develop`. Quando `develop` raggiunge una tappa, viene unito a `main`.

```
 main      ●───────────────────────────────●  v0.1  (solo versioni finite)
            \                             /
 develop     ●────●─────────●────────────●        (il cantiere: pezzi finiti)
                  \        / \          /
 feature/…         ●──●──●    ●──●──●──●          (un ramo per ogni pezzo di lavoro)
```

---

## 2. I rami

| Ramo | Cos'è | Chi ci scrive |
|---|---|---|
| `main` | La **vetrina**: solo versioni finite e funzionanti, segnate con un'etichetta (`v0.1`, `v0.2`…) | Solo con un merge da `develop`, alle tappe |
| `develop` | Il **cantiere**: qui si uniscono i pezzi finiti | Solo con un merge da un ramo di lavoro |
| `feature/nome` | Una **funzionalità nuova** (es. `feature/account`) | Tu, liberamente |
| `fix/nome` | La **correzione di un errore** (es. `fix/login-maiuscole`) | Tu, liberamente |
| `docs/nome` | Solo **documenti** (es. `docs/analisi-v06`) | Tu, liberamente |
| `sandbox/nome` | **Prove ed esperimenti**, da non unire mai | Tu, liberamente |

**Nomi dei rami:** minuscolo, parole separate da trattini, niente spazi né accenti. Brevi ma chiari: `feature/foto-eventi`, non `feature/prova2`.

---

## 3. Il ciclo di lavoro (passo passo)

Esempio: costruire la registrazione degli account.

1. **Parti aggiornato.** Vai su `develop` e scarica le novità da GitHub.
   *GitHub Desktop:* Current Branch → `develop`, poi **Fetch origin** (e **Pull origin** se compare).
2. **Crea il ramo di lavoro** partendo da `develop`.
   *GitHub Desktop:* Current Branch → **New Branch** → nome `feature/account`, "based on" `develop`.
3. **Lavora e fai commit spesso**, a piccoli passi (vedi sezione 4). Un commit ogni volta che una piccola cosa funziona.
4. **Manda il ramo su GitHub** ogni tanto, così è al sicuro.
   *GitHub Desktop:* **Publish branch** la prima volta, poi **Push origin**.
5. **Quando il pezzo è finito e funziona:** apri una **Pull Request** da `feature/account` verso `develop`.
   *GitHub Desktop:* Branch → **Create Pull Request** (si apre GitHub nel browser; controlla che sia "base: develop").
   La Pull Request è il momento per **rileggere** tutte le modifiche insieme (anche con Claude) prima di unirle.
6. **Unisci** la Pull Request su GitHub (**Merge pull request**) e **cancella il ramo** (GitHub lo propone con un pulsante).
7. Torna al punto 1 per il pezzo successivo.

**Regola d'oro:** un ramo = un argomento. Se mentre lavori agli account trovi un errore negli eventi, annotalo e correggilo dopo, in un ramo `fix/…` suo.

---

## 4. I messaggi di commit

Si usa lo stesso stile dei commit già presenti: **tipo, due punti, cosa è cambiato**, in italiano, al presente o come descrizione breve.

| Tipo | Quando | Esempio |
|---|---|---|
| `feat:` | Funzionalità nuova | `feat: registrazione con email e password` |
| `fix:` | Correzione di un errore | `fix: username con maiuscole accettato due volte` |
| `docs:` | Solo documenti | `docs: aggiornata analisi alla v0.6` |
| `refactor:` | Riorganizzare il codice senza cambiare cosa fa | `refactor: spostati i DTO degli eventi` |
| `test:` | Test automatici | `test: controlli sulla data nel passato` |
| `chore:` | Manutenzione (dipendenze, configurazione) | `chore: tolto MongoDB dal docker-compose` |

Il titolo resta sotto i 70 caratteri circa. Se serve, sotto si aggiunge una descrizione più lunga.

---

## 5. Le tappe su `main`

- Quando `develop` raggiunge una tappa dell'ordine di costruzione (vedi `ARCHITETTURA.md`, sezione 8) e tutto funziona, si apre una Pull Request da `develop` verso `main` e la si unisce.
- Poi si mette un'**etichetta** (tag) con il numero di versione.

| Versione | Quando |
|---|---|
| `v0.1` | Dopo il passo 3: ci si registra, si pubblica un evento e lo si vede in elenco |
| `v0.2` | Dopo il passo 5: foto, ricerca con filtri e distanza |
| `v1.0` | Dopo il passo 8: tutto l'MVP dell'analisi |

---

## 6. Cose da non fare mai

- **Non mettere mai su git password, token o chiavi** (es. il segreto di Google). Vanno in un file `.env`, che è già escluso da git (`.gitignore`).
- **Non mettere su git le foto caricate dagli utenti** (cartella `media/`).
- **Non lavorare con due copie del progetto.** L'unica copia è `~/Developer/FUNder`.
- **Non unire `sandbox/…` in `develop`.** Le prove si rifanno pulite in un ramo `feature/…`.

---

## 7. Stato attuale dei rami

| Ramo | Stato |
|---|---|
| `main` | **v0.1** (passi 1-3: fondamenta, account, categorie ed eventi) |
| `develop` | Uguale a `main` finché non si unisce un nuovo passo |
| `feature/foto` | **Passo 4**: foto degli eventi (da 1 a 3, ridimensionate, senza dati EXIF). In attesa di Pull Request verso `develop` |
| `feature/ricerca-mappa` | **Passo 5**: ricerca per distanza (PostGIS), geocodifica con Nominatim, mappa con puntina. Creato da `feature/foto`: va unito dopo la PR del passo 4 |
| `feature/profili` | **Passo 6**: profili pubblici, segui, impostazioni, eliminazione account. Creato da `feature/ricerca-mappa`: va unito dopo la PR del passo 5 |
| `feature/admin` | **Passo 7**: pannello admin (nascondi/cancella eventi, sospendi utenti, categorie). Creato da `feature/profili`: va unito dopo la PR del passo 6 |
| `feature/google` | **Passo 8**: accesso con Google (spento finché non c'è l'ID cliente: vedi `docs/GOOGLE.md`). Creato da `feature/admin`: va unito dopo la PR del passo 7 |
| `sandbox/tech-test` | Archivio delle prime prove, solo sul computer. Da non unire |

I rami `feature/fondamenta`, `feature/account` e `feature/eventi` sono già stati unificati con le Pull Request #1, #2 e #3 e si possono cancellare.
