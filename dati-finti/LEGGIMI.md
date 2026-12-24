# Dati finti per la dashboard

Servono a vedere i grafici pieni sul proprio computer. **Da non usare mai sul sito vero.**

Aggiungerli:

```bash
docker exec -i funder-postgres psql -U funder_user -d funder_db < dati-finti/aggiungi.sql
```

Toglierli:

```bash
docker exec -i funder-postgres psql -U funder_user -d funder_db < dati-finti/togli.sql
```

## Eventi già finiti (per le recensioni e i preferiti «Già passati»)

8 eventi passati dei profili di prova, con partecipanti, cuori e recensioni degli utenti inventati
(servono quelli di `aggiungi.sql`). Quartiere Isola e Parco Attivo risultano presenti a qualche evento,
senza aver scritto una recensione, così si può provare con loro.

```bash
bash dati-finti/eventi-passati.sh
```

Toglierli (con le loro foto):

```bash
bash dati-finti/togli-eventi-passati.sh
```

## Eventi passati di un account, con un ospite che c'era

Per vedere il profilo di un account vero con eventi già finiti, recensioni e commenti:

```bash
bash dati-finti/eventi-passati-di.sh <chi-organizza> <ospite>
```

Aggiunge 6 eventi finiti di `<chi-organizza>` (da 3 a 70 giorni fa) con partecipanti, cuori, recensioni e commenti
degli utenti inventati, e qualche commento con risposta sugli eventi in arrivo. L'`<ospite>` c'era: ha già recensito
due eventi, ne ha uno da recensire (con l'avviso nella campanella), uno troppo vecchio per recensirlo, e tre nei
Preferiti «Già passati». Si tolgono insieme agli altri con `bash dati-finti/togli-eventi-passati.sh`.
