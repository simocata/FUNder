-- DATI FINTI: 8 eventi già finiti dei profili di prova, con partecipanti, cuori e recensioni.
-- SOLO per il database sul proprio computer. Si lanciano con eventi-passati.sh, si tolgono con togli-eventi-passati.sh.
-- I partecipanti e i voti vengono dagli utenti inventati di aggiungi.sql (se non ci sono, gli eventi restano senza).
-- Riconoscibili dalla descrizione, che finisce con "(Evento passato di esempio.)".
BEGIN;

-- Un numero "a caso" tra 0 e 1 fisso per ogni coppia (persona, evento): random() nei join
-- PostgreSQL a volte lo calcola una volta sola per tutto l'evento.
CREATE FUNCTION pg_temp.caso(a bigint, b bigint, sale text) RETURNS float8 LANGUAGE sql IMMUTABLE AS
  $$ SELECT (hashtext(a || '-' || b || '-' || sale) & 65535) / 65536.0 $$;

CREATE TEMP TABLE passati (chiave int, giorni int, inizia time, ore numeric, organizzatore text, titolo text,
    descrizione text, luogo text, indirizzo text, lat float8, lon float8, prezzo numeric, categorie text[],
    iscrizioni boolean, quota float8, id bigint) ON COMMIT DROP;

INSERT INTO passati VALUES
 (1,  2, '21:00', 2.5, 'circolo.navigli', 'Jam session sul Naviglio',
  'Musicisti del quartiere sul palco a turno: porta il tuo strumento o vieni ad ascoltare.',
  'Locale Il Molo (finto)', 'Alzaia Naviglio Grande, Milano', 45.4514, 9.1724, 8, '{concerti,musica}', false, 0.15, null),
 (2,  9, '19:00', 2.5, 'circolo.navigli', 'Degustazione di vini naturali',
  'Cinque vini di piccoli produttori, raccontati da chi li fa. Con taglieri.',
  'Cantina 33 (finta)', 'Via Vigevano, Milano', 45.452, 9.169, 15, '{bere,mangiare}', false, 0.10, null),
 (3, 35, '22:00', 3, 'circolo.navigli', 'Notte dei vinili anni ''80',
  'Solo vinili, solo anni ''80. Si balla fino a tardi.',
  'Cantina 33 (finta)', 'Via Vigevano, Milano', 45.452, 9.169, 5, '{musica}', false, 0.12, null),
 (4,  5, '10:00', 8, 'quartiere.isola', 'Mercatino del riuso',
  'Vestiti, libri e oggetti di seconda mano: si compra, si scambia, si regala.',
  'Piazza degli artigiani', 'Piazza Minniti, Milano', 45.4873, 9.1881, 0, '{mercatini,famiglia}', false, 0.14, null),
 (5, 14, '15:00', 3, 'quartiere.isola', 'Laboratorio di ceramica',
  'Un pomeriggio con le mani nell''argilla: si torna a casa con la propria tazza. Posti limitati.',
  'Spazio Vetro (finto)', 'Via Tortona, Milano', 45.4515, 9.164, 20, '{arte,famiglia}', true, 0.06, null),
 (6, 27, '21:00', 2, 'quartiere.isola', 'Quiz musicale al pub',
  'Squadre da 2 a 6: indovina la canzone dalle prime note. Premi per i primi tre.',
  'Pub La Civetta (finto)', 'Via Borsieri, Milano', 45.4878, 9.1885, 0, '{bere,cultura}', false, 0.09, null),
 (7, 20, '07:30', 1.5, 'parco.attivo', 'Corsa al parco all''alba',
  '5 km di corsa tranquilla, a ritmo di chiacchiera. Colazione insieme alla fine.',
  'Ritrovo all''Arco', 'Piazza Sempione, Milano', 45.4757, 9.1724, 0, '{sport,all-aperto}', false, 0.08, null),
 (8, 50, '20:30', 2.5, 'parco.attivo', 'Cinema all''aperto d''autunno',
  'Un classico sotto le stelle, con coperte e castagne.',
  'Sala Parco (finta)', 'Viale Alemagna, Milano', 45.473, 9.17, 6, '{cinema}', false, 0.11, null);

-- Gli eventi
WITH nuovi AS (
  INSERT INTO evento (organizzatore_id, titolo, descrizione, inizio, fine, luogo, indirizzo, latitudine, longitudine,
                      prezzo, chiedi_partecipazione, iscrizioni_aperte, posti_limitati, posti_massimi, visite,
                      creato_il, com_e_andata_chiesto_il)
  SELECT a.id, p.titolo, p.descrizione || ' (Evento passato di esempio.)',
         ((current_date - p.giorni) + p.inizia) AT TIME ZONE 'Europe/Rome',
         ((current_date - p.giorni) + p.inizia) AT TIME ZONE 'Europe/Rome' + make_interval(mins => (p.ore * 60)::int),
         p.luogo, p.indirizzo, p.lat, p.lon, p.prezzo, NOT p.iscrizioni, p.iscrizioni, p.iscrizioni,
         CASE WHEN p.iscrizioni THEN 15 END, 40 + floor(random() * 260)::int,
         now() - make_interval(days => p.giorni + 10 + floor(random() * 20)::int),
         -- L'avviso «… è finito: lascia una recensione» parte da solo solo per l'evento di 2 giorni fa
         CASE WHEN p.giorni > 2 THEN now() END
  FROM passati p JOIN account a ON a.username = p.organizzatore
  RETURNING id, titolo)
UPDATE passati p SET id = n.id FROM nuovi n WHERE n.titolo = p.titolo;

INSERT INTO evento_categoria (evento_id, categoria_id)
SELECT p.id, c.id FROM passati p JOIN categoria c ON c.slug = ANY (p.categorie);

-- Le foto (i file li copia eventi-passati.sh)
INSERT INTO foto (evento_id, percorso, percorso_miniatura, posizione)
SELECT id, 'eventi/passato-' || chiave || '.jpg', 'eventi/passato-' || chiave || '-mini.jpg', 0 FROM passati;

-- Chi c'era: utenti inventati a caso ("Ci vado", o iscritti per il laboratorio, al massimo 14 posti)
INSERT INTO partecipazione (account_id, evento_id, risposta, aggiornato_il)
SELECT a.id, p.id, 'SI', e.inizio - make_interval(days => 1 + floor(random() * 10)::int)
FROM passati p JOIN evento e ON e.id = p.id CROSS JOIN account a
WHERE NOT p.iscrizioni AND a.email LIKE '%@dati-finti.test' AND pg_temp.caso(a.id, p.id, 'ci-va') < p.quota;

INSERT INTO iscrizione (account_id, evento_id, persone, creato_il)
SELECT a.id, p.id, 1, now() - make_interval(days => p.giorni + 2)
FROM passati p CROSS JOIN LATERAL (
  SELECT id FROM account WHERE email LIKE '%@dati-finti.test' ORDER BY random() LIMIT 14) a
WHERE p.iscrizioni;

-- Qualcuno ha detto "Forse"
INSERT INTO partecipazione (account_id, evento_id, risposta)
SELECT a.id, p.id, 'FORSE'
FROM passati p CROSS JOIN account a
WHERE NOT p.iscrizioni AND a.email LIKE '%@dati-finti.test' AND pg_temp.caso(a.id, p.id, 'forse') < 0.04
ON CONFLICT DO NOTHING;

-- I profili di prova Quartiere Isola e Parco Attivo c'erano a qualche evento (senza votare: possono provarci loro)
INSERT INTO partecipazione (account_id, evento_id, risposta)
SELECT a.id, p.id, 'SI' FROM passati p JOIN account a
  ON (a.username = 'quartiere.isola' AND p.chiave IN (1, 2)) OR (a.username = 'parco.attivo' AND p.chiave IN (1, 4))
ON CONFLICT DO NOTHING;

-- Cuori
INSERT INTO preferito (account_id, evento_id, creato_il)
SELECT a.id, p.id, now() - make_interval(days => p.giorni + 1 + floor(random() * 10)::int)
FROM passati p CROSS JOIN account a
WHERE a.email LIKE '%@dati-finti.test' AND pg_temp.caso(a.id, p.id, 'cuore') < 0.10
ON CONFLICT DO NOTHING;

-- Le recensioni: più o meno metà di chi c'era, soprattutto 4 e 5 stelle; 6 su 10 con un commento
CREATE TEMP TABLE voti ON COMMIT DROP AS
SELECT c.evento_id, c.account_id, e.fine,
       CASE WHEN r < 0.48 THEN 5 WHEN r < 0.80 THEN 4 WHEN r < 0.93 THEN 3 WHEN r < 0.98 THEN 2 ELSE 1 END AS voto,
       pg_temp.caso(c.account_id, c.evento_id, 'commento') < 0.6 AS commenta,
       pg_temp.caso(c.account_id, c.evento_id, 'quale') AS scelta
FROM (SELECT evento_id, account_id FROM partecipazione WHERE risposta = 'SI'
      UNION SELECT evento_id, account_id FROM iscrizione) c
JOIN passati p ON p.id = c.evento_id
JOIN evento e ON e.id = c.evento_id
JOIN account a ON a.id = c.account_id AND a.email LIKE '%@dati-finti.test'
CROSS JOIN LATERAL (SELECT pg_temp.caso(c.account_id, c.evento_id, 'stelle') AS r) x
WHERE pg_temp.caso(c.account_id, c.evento_id, 'vota') < 0.5;

INSERT INTO recensione (evento_id, account_id, voto, testo, creata_il, modificata_il)
SELECT v.evento_id, v.account_id, v.voto,
       CASE WHEN v.commenta THEN (CASE v.voto
         WHEN 5 THEN (ARRAY['Serata bellissima, da rifare!', 'Organizzazione perfetta, tutto puntuale.',
                            'Atmosfera fantastica, ci torno sicuro.', 'Mi è piaciuto tantissimo!',
                            'Gente simpatica e posto bellissimo.', 'Il migliore del mese, bravi!'])[1 + floor(v.scelta * 6)::int]
         WHEN 4 THEN (ARRAY['Molto bello, un po'' di coda all''ingresso.', 'Bello, ma faceva un po'' freddo.',
                            'Carino, prezzo giusto.', 'Bene, ma dal fondo si sentiva poco.'])[1 + floor(v.scelta * 4)::int]
         WHEN 3 THEN (ARRAY['Così così, mi aspettavo di più.', 'Carino ma troppo affollato.'])[1 + floor(v.scelta * 2)::int]
         WHEN 2 THEN 'Iniziato con molto ritardo e poca organizzazione.'
         ELSE 'Non mi è piaciuto per niente.' END) END,
       t.quando, t.quando
FROM voti v
CROSS JOIN LATERAL (SELECT least(v.fine + make_interval(hours => 1 + floor(v.scelta * 36)::int), now() - make_interval(mins => 30 + floor(v.scelta * 300)::int)) AS quando) t;

-- Riepilogo
SELECT p.titolo, p.giorni AS "giorni fa",
       (SELECT count(*) FROM partecipazione WHERE evento_id = p.id AND risposta = 'SI')
         + (SELECT count(*) FROM iscrizione WHERE evento_id = p.id) AS "c'erano",
       (SELECT count(*) FROM recensione WHERE evento_id = p.id) AS voti,
       (SELECT round(avg(voto), 1) FROM recensione WHERE evento_id = p.id) AS media
FROM passati p ORDER BY p.giorni;

COMMIT;
