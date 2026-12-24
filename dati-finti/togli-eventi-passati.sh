#!/bin/bash
# Toglie gli eventi passati di esempio e le loro foto. Da lanciare dalla cartella del progetto.
set -e
cd "$(dirname "$0")/.."
docker exec -i funder-postgres psql -q -U funder_user -d funder_db < dati-finti/togli-eventi-passati.sql
rm -f backend/media/eventi/passato-[1-8].jpg backend/media/eventi/passato-[1-8]-mini.jpg
rm -f backend/media/eventi/passato-di-[1-6].jpg backend/media/eventi/passato-di-[1-6]-mini.jpg
