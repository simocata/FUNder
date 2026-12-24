-- Toglie gli eventi passati di esempio inseriti con eventi-passati.sql ed eventi-passati-di.sql (con partecipanti, cuori, voti e foto nel database).
BEGIN;
DELETE FROM notifica WHERE link IN (
  SELECT '/eventi/' || id || '#recensioni' FROM evento WHERE descrizione LIKE '%(Evento passato di esempio.)');
DELETE FROM evento WHERE descrizione LIKE '%(Evento passato di esempio.)'; -- il resto se ne va da solo
-- I commenti degli utenti inventati sugli altri eventi (quelli di eventi-passati-di.sql)
DELETE FROM domanda WHERE account_id IN (SELECT id FROM account WHERE email LIKE '%@dati-finti.test');
COMMIT;
