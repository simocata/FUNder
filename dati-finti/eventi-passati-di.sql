-- DATI FINTI: 6 eventi già finiti di un account a scelta, con partecipanti, cuori, recensioni e commenti,
-- più un "ospite" che c'era (per provare a guardarli, recensirli e trovarli nei Preferiti «Già passati»),
-- e qualche commento con risposta sugli eventi in arrivo.
-- SOLO per il database sul proprio computer. Si lancia con eventi-passati-di.sh, si toglie con togli-eventi-passati.sh.
-- Variabili (le passa lo script): organizzatore, ospite (gli username).
BEGIN;

CREATE FUNCTION pg_temp.caso(a bigint, b bigint, sale text) RETURNS float8 LANGUAGE sql IMMUTABLE AS
  $$ SELECT (hashtext(a || '-' || b || '-' || sale) & 65535) / 65536.0 $$;

CREATE TEMP TABLE persone ON COMMIT DROP AS
SELECT (SELECT id FROM account WHERE lower(username) = lower(:'organizzatore')) AS organizzatore,
       (SELECT id FROM account WHERE lower(username) = lower(:'ospite')) AS ospite;

DO $$ BEGIN
  IF (SELECT organizzatore IS NULL OR ospite IS NULL FROM persone) THEN
    RAISE EXCEPTION 'Non trovo uno dei due account: controlla gli username';
  END IF;
END $$;

-- foto: il numero del file passato-N.jpg copiato da eventi-passati-di.sh
CREATE TEMP TABLE passati (chiave int, giorni int, inizia time, ore numeric, titolo text, descrizione text,
    luogo text, indirizzo text, lat float8, lon float8, prezzo numeric, categorie text[], quota float8, id bigint)
    ON COMMIT DROP;

INSERT INTO passati VALUES
 (1,  3, '20:30', 3, 'Serata giochi da tavolo',
  'Catan, Dixit, Codenames e tanti altri: tavoli per principianti ed esperti, si gioca a squadre.',
  'Ludoteca Il Dado (finta)', 'Via Padova, Milano', 45.4945, 9.2160, 5, '{cultura,famiglia}', 0.12, null),
 (2,  8, '19:30', 3, 'Aperitivo di Natale in cortile',
  'Vin brulè, panettone e musica dal vivo nel cortile, con gli auguri per tutti.',
  'Cortile di via Lomellina (finto)', 'Via Lomellina, Milano', 45.4630, 9.2235, 10, '{bere,musica}', 0.14, null),
 (3, 16, '10:00', 4, 'Torneo di calcetto benefico',
  'Squadre da 5, iscrizione a offerta: il ricavato va alla biblioteca di quartiere.',
  'Campo dell''oratorio (finto)', 'Via Bellezza, Milano', 45.4500, 9.1960, 0, '{sport,all-aperto}', 0.10, null),
 (4, 25, '18:00', 2, 'Presentazione del libro «Le vie del quartiere»',
  'L''autrice racconta storie e curiosità delle strade di casa nostra. Segue firma copie.',
  'Libreria Sottosopra (finta)', 'Corso di Porta Romana, Milano', 45.4560, 9.1960, 0, '{letteratura,cultura}', 0.08, null),
 (5, 40, '21:00', 3, 'Concerto acustico sul terrazzo',
  'Chitarra e voce al tramonto: cover e qualche pezzo originale.',
  'Terrazza Martini (finta)', 'Piazza Diaz, Milano', 45.4630, 9.1900, 12, '{concerti,musica}', 0.13, null),
 (6, 70, '12:00', 5, 'Grigliata di fine estate',
  'Brace accesa da mezzogiorno: carne, verdure e anguria per tutti. Porta un amico.',
  'Parco Lambro, area picnic', 'Via Feltre, Milano', 45.4980, 9.2420, 7, '{mangiare,all-aperto}', 0.11, null);

WITH nuovi AS (
  INSERT INTO evento (organizzatore_id, titolo, descrizione, inizio, fine, luogo, indirizzo, latitudine, longitudine,
                      prezzo, chiedi_partecipazione, iscrizioni_aperte, posti_limitati, visite, creato_il,
                      com_e_andata_chiesto_il)
  SELECT (SELECT organizzatore FROM persone), p.titolo, p.descrizione || ' (Evento passato di esempio.)',
         ((current_date - p.giorni) + p.inizia) AT TIME ZONE 'Europe/Rome',
         ((current_date - p.giorni) + p.inizia) AT TIME ZONE 'Europe/Rome' + make_interval(mins => (p.ore * 60)::int),
         p.luogo, p.indirizzo, p.lat, p.lon, p.prezzo, true, false, false, 40 + floor(random() * 260)::int,
         now() - make_interval(days => p.giorni + 10 + floor(random() * 20)::int),
         now() -- l'avviso di fine evento lo mettiamo noi qui sotto, solo all'ospite
  FROM passati p
  RETURNING id, titolo)
UPDATE passati p SET id = n.id FROM nuovi n WHERE n.titolo = p.titolo;

INSERT INTO evento_categoria (evento_id, categoria_id)
SELECT p.id, c.id FROM passati p JOIN categoria c ON c.slug = ANY (p.categorie);

INSERT INTO foto (evento_id, percorso, percorso_miniatura, posizione)
SELECT id, 'eventi/passato-di-' || chiave || '.jpg', 'eventi/passato-di-' || chiave || '-mini.jpg', 0 FROM passati;

-- Chi c'era: utenti inventati a caso, qualcuno "Forse"
INSERT INTO partecipazione (account_id, evento_id, risposta, aggiornato_il)
SELECT a.id, p.id, CASE WHEN pg_temp.caso(a.id, p.id, 'forse') < 0.2 THEN 'FORSE' ELSE 'SI' END,
       e.inizio - make_interval(days => 1 + floor(random() * 10)::int)
FROM passati p JOIN evento e ON e.id = p.id CROSS JOIN account a
WHERE a.email LIKE '%@dati-finti.test' AND pg_temp.caso(a.id, p.id, 'ci-va') < p.quota;

INSERT INTO preferito (account_id, evento_id, creato_il)
SELECT a.id, p.id, now() - make_interval(days => p.giorni + 1 + floor(random() * 10)::int)
FROM passati p CROSS JOIN account a
WHERE a.email LIKE '%@dati-finti.test' AND pg_temp.caso(a.id, p.id, 'cuore') < 0.10
ON CONFLICT DO NOTHING;

-- Le recensioni dei finti: circa metà di chi c'era (sotto i 30 giorni dalla fine, come vuole il sito)
CREATE TEMP TABLE voti ON COMMIT DROP AS
SELECT pa.evento_id, pa.account_id, e.fine,
       CASE WHEN r < 0.45 THEN 5 WHEN r < 0.78 THEN 4 WHEN r < 0.92 THEN 3 WHEN r < 0.97 THEN 2 ELSE 1 END AS voto,
       pg_temp.caso(pa.account_id, pa.evento_id, 'commento') < 0.6 AS commenta,
       pg_temp.caso(pa.account_id, pa.evento_id, 'quale') AS scelta
FROM partecipazione pa
JOIN passati p ON p.id = pa.evento_id
JOIN evento e ON e.id = pa.evento_id
JOIN account a ON a.id = pa.account_id AND a.email LIKE '%@dati-finti.test'
CROSS JOIN LATERAL (SELECT pg_temp.caso(pa.account_id, pa.evento_id, 'stelle') AS r) x
WHERE pa.risposta IN ('SI', 'FORSE') AND pg_temp.caso(pa.account_id, pa.evento_id, 'vota') < 0.5;

INSERT INTO recensione (evento_id, account_id, voto, testo, creata_il, modificata_il)
SELECT v.evento_id, v.account_id, v.voto,
       CASE WHEN v.commenta THEN (CASE v.voto
         WHEN 5 THEN (ARRAY['Serata bellissima, da rifare!', 'Organizzato benissimo, grazie!',
                            'Atmosfera fantastica, ci torno sicuro.', 'Mi è piaciuto tantissimo!',
                            'Gente simpatica e posto bellissimo.', 'Il migliore del mese, bravi!'])[1 + floor(v.scelta * 6)::int]
         WHEN 4 THEN (ARRAY['Molto bello, un po'' di coda all''inizio.', 'Bello, ma faceva un po'' freddo.',
                            'Carino, prezzo giusto.', 'Bene, la prossima volta più posti a sedere.'])[1 + floor(v.scelta * 4)::int]
         WHEN 3 THEN (ARRAY['Così così, mi aspettavo di più.', 'Carino ma troppo affollato.'])[1 + floor(v.scelta * 2)::int]
         WHEN 2 THEN 'Iniziato con molto ritardo.'
         ELSE 'Non mi è piaciuto per niente.' END) END,
       t.quando, t.quando
FROM voti v
CROSS JOIN LATERAL (SELECT least(v.fine + make_interval(hours => 1 + floor(v.scelta * 36)::int),
                                 now() - make_interval(mins => 30 + floor(v.scelta * 300)::int)) AS quando) t;

-- L'ospite:
--  1 (3 giorni fa)   "Ci vado", nessuna recensione: può lasciarla ora (e ha l'avviso nella campanella)
--  2 (8 giorni fa)   "Ci vado", recensione da 5 stelle, e un commento con la risposta di chi organizza
--  3 (16 giorni fa)  "Forse", recensione da 3 stelle (la può cambiare)
--  5 (40 giorni fa)  "Ci vado", nessuna recensione: sono passati più di 30 giorni, non si può più
--  cuori su 1, 2 e 6: li trova nei Preferiti «Già passati»
INSERT INTO partecipazione (account_id, evento_id, risposta)
SELECT (SELECT ospite FROM persone), id, CASE WHEN chiave = 3 THEN 'FORSE' ELSE 'SI' END
FROM passati WHERE chiave IN (1, 2, 3, 5)
ON CONFLICT (account_id, evento_id) DO UPDATE SET risposta = excluded.risposta;

INSERT INTO recensione (evento_id, account_id, voto, testo, creata_il, modificata_il)
SELECT p.id, (SELECT ospite FROM persone), x.voto, x.testo, e.fine + interval '20 hours', e.fine + interval '20 hours'
FROM passati p JOIN evento e ON e.id = p.id
JOIN (VALUES (2, 5, 'Il vin brulè era perfetto e il coro dei bambini bellissimo. Bravi!'),
             (3, 3, 'Bella iniziativa, ma le partite sono iniziate con un''ora di ritardo.')) x(chiave, voto, testo)
  ON x.chiave = p.chiave
ON CONFLICT DO NOTHING;

INSERT INTO preferito (account_id, evento_id)
SELECT (SELECT ospite FROM persone), id FROM passati WHERE chiave IN (1, 2, 6)
ON CONFLICT DO NOTHING;

INSERT INTO notifica (account_id, testo, link, creato_il)
SELECT (SELECT ospite FROM persone), '«' || p.titolo || '» è finito: lascia una recensione',
       '/eventi/' || p.id || '#recensioni', e.fine + interval '10 minutes'
FROM passati p JOIN evento e ON e.id = p.id WHERE p.chiave = 1;

-- Commenti: domande e risposte (stessa posizione nei due elenchi)
CREATE TEMP TABLE frasi (n int, domanda text, risposta text) ON COMMIT DROP;
INSERT INTO frasi VALUES
 (1, 'C''è un parcheggio vicino?', 'Sì, c''è un parcheggio gratuito a 200 metri.'),
 (2, 'Si può portare il cane?', 'Certo, purché al guinzaglio!'),
 (3, 'Serve prenotare o si può arrivare direttamente?', 'Non serve, basta presentarsi.'),
 (4, 'Ci sono opzioni vegetariane?', 'Sì, ci saranno anche piatti vegetariani e vegani.'),
 (5, 'È adatto ai bambini?', 'Assolutamente sì, ci sarà anche un angolo per i più piccoli.'),
 (6, 'A che ora finisce più o meno?', 'Contiamo di chiudere verso mezzanotte.'),
 (7, 'Si paga all''ingresso?', 'Sì, all''ingresso, anche con carta.'),
 (8, 'Se piove si fa lo stesso?', 'Sì, abbiamo uno spazio al coperto.'),
 (9, 'Ci vengo con due amici, c''è posto?', 'Venite pure, c''è posto per tutti!'),
 (10, 'Bellissima idea, ci sarò!', null),
 (11, 'L''anno scorso era stupendo, non vedo l''ora.', null),
 (12, 'C''è la metro vicino?', 'La fermata più vicina è a 5 minuti a piedi.');

-- Su ogni evento in arrivo (che si vede) da 1 a 3 commenti di utenti inventati; chi organizza risponde a 2 su 3
WITH scelti AS (
  SELECT e.id AS evento_id, e.organizzatore_id, e.creato_il, g.k,
         (SELECT id FROM account WHERE email LIKE '%@dati-finti.test'
          ORDER BY pg_temp.caso(id, e.id, 'chi' || g.k) LIMIT 1) AS account_id,
         1 + floor(pg_temp.caso(e.id, g.k, 'frase') * 12)::int AS n
  FROM evento e JOIN account o ON o.id = e.organizzatore_id AND NOT o.sospeso
  CROSS JOIN generate_series(1, 3) g(k)
  WHERE e.visibile AND e.inizio > now() AND g.k <= 1 + floor(pg_temp.caso(e.id, 0, 'quanti') * 3)::int)
INSERT INTO domanda (evento_id, account_id, testo, creata_il, risposta, risposta_il)
SELECT s.evento_id, s.account_id, f.domanda, q.quando,
       CASE WHEN pg_temp.caso(s.evento_id, s.k, 'risponde') < 0.67 THEN f.risposta END,
       CASE WHEN f.risposta IS NOT NULL AND pg_temp.caso(s.evento_id, s.k, 'risponde') < 0.67
            THEN q.quando + interval '3 hours' END
FROM scelti s JOIN frasi f ON f.n = s.n
CROSS JOIN LATERAL (SELECT greatest(s.creato_il, now() - interval '4 days')
                           + make_interval(mins => (s.k * 300 + floor(pg_temp.caso(s.evento_id, s.k, 'ora') * 200))::int)
                           AS quando) q
WHERE s.account_id IS NOT NULL;

-- Sugli eventi passati: un paio di commenti di utenti inventati, e quello dell'ospite sull'evento 2
INSERT INTO domanda (evento_id, account_id, testo, creata_il, risposta, risposta_il)
SELECT p.id, a.id, x.testo, e.inizio - interval '2 days', x.risposta,
       CASE WHEN x.risposta IS NOT NULL THEN e.inizio - interval '1 day' END
FROM passati p JOIN evento e ON e.id = p.id
JOIN (VALUES (1, 'Si può venire anche senza conoscere i giochi?', 'Certo, spieghiamo noi le regole a ogni tavolo.'),
             (3, 'Le squadre si possono formare sul posto?', 'Sì, chi viene da solo lo mettiamo in una squadra.'),
             (4, 'Si potrà comprare il libro sul posto?', 'Sì, la libreria avrà le copie.'),
             (6, 'Bisogna portare qualcosa?', 'Solo la voglia di stare insieme, al resto pensiamo noi!')) x(chiave, testo, risposta)
  ON x.chiave = p.chiave
CROSS JOIN LATERAL (SELECT id FROM account WHERE email LIKE '%@dati-finti.test'
                    ORDER BY pg_temp.caso(id, p.id, 'commento-passato') LIMIT 1) a;

INSERT INTO domanda (evento_id, account_id, testo, creata_il, risposta, risposta_il)
SELECT p.id, (SELECT ospite FROM persone), 'Possiamo portare anche il coro dei bambini dell''oratorio?',
       e.inizio - interval '5 days', 'Che bella idea, vi aspettiamo! Vi lascio 15 minuti alle 20.',
       e.inizio - interval '4 days'
FROM passati p JOIN evento e ON e.id = p.id WHERE p.chiave = 2;

-- Riepilogo
SELECT p.titolo, p.giorni AS "giorni fa",
       (SELECT count(*) FROM partecipazione WHERE evento_id = p.id AND risposta IN ('SI', 'FORSE')) AS "c'erano",
       (SELECT count(*) FROM recensione WHERE evento_id = p.id) AS recensioni,
       (SELECT round(avg(voto), 1) FROM recensione WHERE evento_id = p.id) AS media,
       (SELECT count(*) FROM domanda WHERE evento_id = p.id) AS commenti
FROM passati p ORDER BY p.giorni;

SELECT count(*) AS "commenti sugli eventi in arrivo" FROM domanda d JOIN evento e ON e.id = d.evento_id
WHERE e.inizio > now() AND d.account_id IN (SELECT id FROM account WHERE email LIKE '%@dati-finti.test');

COMMIT;
