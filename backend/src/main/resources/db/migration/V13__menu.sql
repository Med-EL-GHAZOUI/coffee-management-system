-- Carte du café. Les prix et les noms restent modifiables depuis l'application.
INSERT INTO categories(name, position) VALUES ('Petit déjeuner', 6) ON CONFLICT (name) DO NOTHING;

INSERT INTO products(category_id, name, sale_price)
SELECT c.id, m.name, m.price
FROM (VALUES
    ('Café', 'Café noir', 12),
    ('Café', 'Café américain', 12),
    ('Café', 'Café crème', 12),
    ('Café', 'Nass nass', 12),
    ('Café', 'Cappuccino', 18),
    ('Café', 'Lait avec Nescafé', 12),
    ('Café', 'Café avec sirop', 15),
    ('Café', 'Café séparé', 15),
    ('Boissons', 'Lait chocolat', 12),
    ('Boissons', 'Lait chaud', 12),
    ('Boissons', 'Lait avec verveine', 12),
    ('Boissons', 'Eau 33 cl', 3),
    ('Boissons', 'Sirop', 4),
    ('Thé', 'Thé', 12),
    ('Thé', 'Verveine', 12),
    ('Thé', 'Lipton', 12),
    ('Jus', 'Jus d''orange', 18),
    ('Jus', 'Jus de pomme', 18),
    ('Jus', 'Jus de banane', 18),
    ('Jus', 'Jus de fraise', 18),
    ('Jus', 'Jus d''avocat', 25),
    ('Jus', 'Jus de mangue', 30),
    ('Jus', 'Jus d''avocat aux fruits secs', 30),
    ('Jus', 'Panaché Dos Olivos', 30),
    ('Snacks', 'Petit pain au chocolat', 8),
    ('Snacks', 'Harcha miel ou beurre', 8),
    ('Snacks', 'Madeleine', 4),
    ('Snacks', 'Rifa 2 fromages amlou', 10),
    ('Snacks', 'Omelette nature', 14),
    ('Snacks', 'Omelette au fromage', 22),
    ('Petit déjeuner', 'Petit déjeuner amis', 25),
    ('Petit déjeuner', 'Petit déjeuner marocain', 30),
    ('Petit déjeuner', 'Petit déjeuner 33', 33),
    ('Petit déjeuner', 'Petit déjeuner 35', 35),
    ('Petit déjeuner', 'Petit déjeuner Dos Olivos', 45)
) AS m(category, name, price)
JOIN categories c ON c.name = m.category
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE lower(p.name) = lower(m.name) AND NOT p.archived);

INSERT INTO supplements(name, price) VALUES ('Extra 5 DH', 5), ('Extra 10 DH', 10) ON CONFLICT (name) DO NOTHING;
