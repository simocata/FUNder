-- Toglie i dati finti inseriti con aggiungi.sql (le visite e i cuori veri restano).
BEGIN;
UPDATE evento e SET visite = greatest(e.visite - s.totale, 0)
FROM (SELECT evento_id, sum(conteggio) AS totale FROM visita_giorno WHERE finta GROUP BY evento_id) s
WHERE e.id = s.evento_id;
DELETE FROM visita_giorno WHERE finta;
DELETE FROM account WHERE email LIKE '%@dati-finti.test'; -- porta via anche i loro cuori
COMMIT;
