-- ============================================================
-- Complément : 1 employé + 1 chef de département par département
-- Fichier : base-2026-12-17-logins-departements.sql
-- Mot de passe pour tous les comptes : Pass@1234 (BCrypt)
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

SET @MDP_BCRYPT = '$2y$10$2J4I1viqDM/1mP4uVjrWzenAh0F7q5JU9ZPq7V7JB8FXjqToz4AYS';

-- Postes dédiés aux chefs de département
INSERT INTO poste (id, idService, nom, intitule, description, idStatut) VALUES
(16, 1, 'Chef de Département Direction Générale', 'Chef de département', 'Encadrement du département Direction Générale', 1),
(17, 3, 'Chef de Département Achats', 'Chef de département', 'Encadrement du département Achats & Approvisionnement', 1),
(18, 5, 'Chef de Département Finance', 'Chef de département', 'Encadrement du département Finance & Comptabilité', 1),
(19, 7, 'Chef de Département Informatique', 'Chef de département', 'Encadrement du département Informatique', 1),
(20, 9, 'Chef de Département Ressources Humaines', 'Chef de département', 'Encadrement du département Ressources Humaines', 1);

-- 1 employé et 1 chef de département par département
INSERT INTO employee (id, nom, prenom, matricule, email, telephone, dateEmbauche, salaire, idPoste, idStatut) VALUES
-- Direction Générale (département 1)
(16, 'Rasoarimalala',     'Mialy',   'EMP016', 'mialy.rasoarimalala@soatech.mg',   '+261 34 11 001 16', '2022-04-04', 1000000.00, 2,  1),
(17, 'Ranaivoson',        'Andry',   'EMP017', 'andry.ranaivoson@soatech.mg',      '+261 34 11 001 17', '2016-01-11', 2800000.00, 16, 1),
-- Achats & Approvisionnement (département 2)
(18, 'Razafindrakoto',    'Nomena',  'EMP018', 'nomena.razafindrakoto@soatech.mg', '+261 34 11 001 18', '2021-08-16', 1150000.00, 4,  1),
(19, 'Rabemananjara',     'Faniry',  'EMP019', 'faniry.rabemananjara@soatech.mg',  '+261 34 11 001 19', '2015-06-08', 2700000.00, 17, 1),
-- Finance & Comptabilité (département 3)
(20, 'Rakotomalala',      'Miranto', 'EMP020', 'miranto.rakotomalala@soatech.mg',  '+261 34 11 001 20', '2020-09-07', 1200000.00, 7,  1),
(21, 'Rasoanaivo',        'Hanta',   'EMP021', 'hanta.rasoanaivo@soatech.mg',      '+261 34 11 001 21', '2014-02-24', 2900000.00, 18, 1),
-- Informatique (département 4)
(22, 'Randrianarisoa',    'Tsiory',  'EMP022', 'tsiory.randrianarisoa@soatech.mg', '+261 34 11 001 22', '2023-01-09', 1250000.00, 11, 1),
(23, 'Rabenandrasana',    'Lova',    'EMP023', 'lova.rabenandrasana@soatech.mg',   '+261 34 11 001 23', '2013-05-20', 3000000.00, 19, 1),
-- Ressources Humaines (département 5)
(24, 'Ravelonarivo',      'Sitraka', 'EMP024', 'sitraka.ravelonarivo@soatech.mg',  '+261 34 11 001 24', '2022-11-14', 1100000.00, 14, 1),
(25, 'Andriamanana',      'Mamy',    'EMP025', 'mamy.andriamanana@soatech.mg',     '+261 34 11 001 25', '2015-10-12', 2750000.00, 20, 1);

-- Chefs de département de référence
UPDATE departement SET idChef = 17 WHERE id = 1;
UPDATE departement SET idChef = 19 WHERE id = 2;
UPDATE departement SET idChef = 21 WHERE id = 3;
UPDATE departement SET idChef = 23 WHERE id = 4;
UPDATE departement SET idChef = 25 WHERE id = 5;

-- Comptes utilisateurs : 1 employee (rôle 1) et 1 chef_departement (rôle 7) par département
INSERT INTO utilisateur (id, idRole, idEmployee, email, mdp) VALUES
(12, 1, 16, 'mialy.rasoarimalala@soatech.mg',   @MDP_BCRYPT), -- employee — Direction Générale
(13, 7, 17, 'andry.ranaivoson@soatech.mg',      @MDP_BCRYPT), -- chef_departement — Direction Générale
(14, 1, 18, 'nomena.razafindrakoto@soatech.mg', @MDP_BCRYPT), -- employee — Achats & Approvisionnement
(15, 7, 19, 'faniry.rabemananjara@soatech.mg',  @MDP_BCRYPT), -- chef_departement — Achats & Approvisionnement
(16, 1, 20, 'miranto.rakotomalala@soatech.mg',  @MDP_BCRYPT), -- employee — Finance & Comptabilité
(17, 7, 21, 'hanta.rasoanaivo@soatech.mg',      @MDP_BCRYPT), -- chef_departement — Finance & Comptabilité
(18, 1, 22, 'tsiory.randrianarisoa@soatech.mg', @MDP_BCRYPT), -- employee — Informatique
(19, 7, 23, 'lova.rabenandrasana@soatech.mg',   @MDP_BCRYPT), -- chef_departement — Informatique
(20, 1, 24, 'sitraka.ravelonarivo@soatech.mg',  @MDP_BCRYPT), -- employee — Ressources Humaines
(21, 7, 25, 'mamy.andriamanana@soatech.mg',     @MDP_BCRYPT); -- chef_departement — Ressources Humaines
