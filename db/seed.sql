BEGIN;

INSERT INTO categorie (nom, tarif_journalier)
VALUES ('Citadine', 35.00),
       ('Berline', 55.00),
       ('SUV', 70.00)
ON CONFLICT (nom) DO NOTHING;

INSERT INTO vehicule (marque, modele, immatriculation, annee, kilometrage, statut, categorie_id)
SELECT demo.marque, demo.modele, demo.immatriculation, demo.annee, demo.kilometrage,
       'DISPONIBLE', categorie.id
FROM (VALUES
    ('Renault', 'Clio', 'DEMO-001', 2023, 18400, 'Citadine'),
    ('Peugeot', '208', 'DEMO-002', 2024, 12300, 'Citadine'),
    ('Volkswagen', 'Passat', 'DEMO-003', 2023, 25700, 'Berline'),
    ('Skoda', 'Octavia', 'DEMO-004', 2024, 16100, 'Berline'),
    ('Renault', 'Austral', 'DEMO-005', 2024, 14200, 'SUV'),
    ('Hyundai', 'Tucson', 'DEMO-006', 2023, 22600, 'SUV')
) AS demo(marque, modele, immatriculation, annee, kilometrage, nom_categorie)
JOIN categorie ON categorie.nom = demo.nom_categorie
ON CONFLICT (immatriculation) DO NOTHING;

COMMIT;
