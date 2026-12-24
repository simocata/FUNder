#!/bin/bash
# Aggiunge 6 eventi già finiti di un account, con recensioni e commenti, e un "ospite" che c'era
# (vedi eventi-passati-di.sql). Aggiunge anche commenti con risposta sugli eventi in arrivo. SOLO sul proprio computer.
# Da lanciare dalla cartella del progetto:
#   bash dati-finti/eventi-passati-di.sh <username-di-chi-organizza> <username-dell-ospite>
# Per toglierli: bash dati-finti/togli-eventi-passati.sh
set -e
cd "$(dirname "$0")/.."
if [ $# -ne 2 ]; then
  echo "Uso: bash dati-finti/eventi-passati-di.sh <chi-organizza> <ospite>"; exit 1
fi
FOTO=backend/media/eventi
copia() { cp "$FOTO/$2.jpg" "$FOTO/passato-di-$1.jpg"; cp "$FOTO/$2-mini.jpg" "$FOTO/passato-di-$1-mini.jpg"; }
copia 1 c3753431-5aa4-4339-98a8-b5888b2dc000   # pub (giochi da tavolo)
copia 2 91b10943-bf8c-40c7-8830-6220ad42dca2   # aperitivo (Natale)
copia 3 c79b9a9f-6edc-4a1d-a4e1-7050d220950c   # corsa (calcetto)
copia 4 bb356d35-b7ca-4c9d-8e51-9dacac363bab   # luci (libro)
copia 5 1ff9e8df-9aec-4724-8c5d-d6fd9ba8678e   # sassofono (concerto)
copia 6 941d1a2d-5194-477f-b4cf-5c6d9dcdd9a6   # mercatino (grigliata)
docker exec -i funder-postgres psql -q -v ON_ERROR_STOP=1 -v organizzatore="$1" -v ospite="$2" \
  -U funder_user -d funder_db < dati-finti/eventi-passati-di.sql
