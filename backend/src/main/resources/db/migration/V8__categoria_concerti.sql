-- La sezione "Concerti" del sito ha la sua categoria
INSERT INTO categoria (nome, slug) VALUES ('Concerti', 'concerti') ON CONFLICT DO NOTHING;
