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
