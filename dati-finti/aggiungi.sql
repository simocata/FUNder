-- DATI FINTI per vedere pieni i grafici della dashboard. SOLO per il database sul proprio computer.
-- Per toglierli: togli.sql
BEGIN;

-- 240 utenti inventati negli ultimi 180 giorni (di più negli ultimi). Non possono accedere.
INSERT INTO account (email, password_hash, data_nascita, username, nome, email_verificata,
                     registrazione_completata, termini_accettati_il, creato_il)
SELECT 'finto' || n || '@dati-finti.test', '!', DATE '1995-01-01', 'finto.' || lpad(n::text, 3, '0'), 'Utente finto ' || n,
       TRUE, TRUE, now(), now() - make_interval(days => floor(180 * power(random(), 1.7))::int)
FROM generate_series(1, 240) n
ON CONFLICT DO NOTHING;

-- Gli eventi di prova risultano pubblicati in giorni diversi
UPDATE evento SET creato_il = now() - make_interval(days => floor(60 * power(random(), 1.5))::int)
WHERE organizzatore_id IN (SELECT id FROM account WHERE email LIKE '%@funder.test');

-- Cuori messi dagli utenti inventati
INSERT INTO preferito (account_id, evento_id, creato_il)
SELECT a.id, e.id, a.creato_il + (now() - a.creato_il) * random()
FROM account a CROSS JOIN evento e
WHERE a.email LIKE '%@dati-finti.test' AND random() < 0.12
ON CONFLICT DO NOTHING;

-- Visite degli ultimi 180 giorni (se oggi un evento ha già visite vere, restano quelle)
WITH popolarita AS (SELECT id, 1 + random() * 11 AS base FROM evento),
     nuove AS (
         INSERT INTO visita_giorno (evento_id, giorno, conteggio, finta)
         SELECT p.id, (now() AT TIME ZONE 'Europe/Rome')::date - d,
                round(p.base * (1 - d / 220.0) * (0.5 + random()))::int, TRUE
         FROM popolarita p CROSS JOIN generate_series(0, 180) d
         ON CONFLICT DO NOTHING
         RETURNING evento_id, conteggio)
UPDATE evento e SET visite = e.visite + s.totale
FROM (SELECT evento_id, sum(conteggio) AS totale FROM nuove GROUP BY evento_id) s
WHERE e.id = s.evento_id;

COMMIT;
