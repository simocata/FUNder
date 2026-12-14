-- Prima pagina del "diario dei lavori" del database.
-- Attiva PostGIS, che serve per cercare gli eventi per distanza ("entro 10 km").
-- Le tabelle (account, eventi, ...) arriveranno nei prossimi file: V2__..., V3__...
CREATE EXTENSION IF NOT EXISTS postgis;
