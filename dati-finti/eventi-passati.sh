#!/bin/bash
# Aggiunge 8 eventi già finiti dei profili di prova (vedi eventi-passati.sql). SOLO sul proprio computer.
# Da lanciare dalla cartella del progetto:  bash dati-finti/eventi-passati.sh
set -e
cd "$(dirname "$0")/.."
FOTO=backend/media/eventi
# Le foto: copie di quelle degli eventi di prova (copie vere, così cancellare un evento non tocca l'altro)
copia() { cp "$FOTO/$2.jpg" "$FOTO/passato-$1.jpg"; cp "$FOTO/$2-mini.jpg" "$FOTO/passato-$1-mini.jpg"; }
copia 1 1ff9e8df-9aec-4724-8c5d-d6fd9ba8678e   # sassofono
copia 2 91b10943-bf8c-40c7-8830-6220ad42dca2   # aperitivo
copia 3 5be95ede-bdd5-451b-8cce-52d7528c3b3e   # vinili
copia 4 941d1a2d-5194-477f-b4cf-5c6d9dcdd9a6   # mercatino
copia 5 bb356d35-b7ca-4c9d-8e51-9dacac363bab   # luci
copia 6 c3753431-5aa4-4339-98a8-b5888b2dc000   # pub
copia 7 c79b9a9f-6edc-4a1d-a4e1-7050d220950c   # corsa
copia 8 6f0ef953-4261-488e-b90b-d78998b4ef8e   # cinema
docker exec -i funder-postgres psql -q -U funder_user -d funder_db < dati-finti/eventi-passati.sql
