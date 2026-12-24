-- Toglie gli eventi passati di esempio inseriti con eventi-passati.sql (con partecipanti, cuori, voti e foto nel database).
BEGIN;
DELETE FROM notifica WHERE link IN (
  SELECT '/eventi/' || id || '#com-e-andata' FROM evento WHERE descrizione LIKE '%(Evento passato di esempio.)');
DELETE FROM evento WHERE descrizione LIKE '%(Evento passato di esempio.)'; -- il resto se ne va da solo
COMMIT;
