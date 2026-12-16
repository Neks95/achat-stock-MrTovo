-- ============================================================
-- Module : Authentification / Organisation
-- Fichier : base-2026-12-16-authentification.sql
-- Cardinalités principales :
--   departement (1) ---- (0,n) service
--   service     (1) ---- (0,n) poste
--   poste       (1) ---- (0,n) employee
--   posteStatut (1) ---- (0,n) poste
--   employeeStatut (1) -- (0,n) employee
--   departement (0,1) -- (0,n) employee  (idChef)
--   service     (0,1) -- (0,n) employee  (idChef)
--   role        (1) ---- (1,n) utilisateur
--   employee    (1) ---- (0,1) utilisateur
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

-- ------------------------------------------------------------
-- Tables
-- ------------------------------------------------------------
CREATE TABLE departement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(1000) NULL,
  idChef INT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `service` (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDepartement INT NOT NULL,
  nom VARCHAR(100) NOT NULL,
  description VARCHAR(1000) NULL,
  idChef INT NULL,
  CONSTRAINT fk_service_departement FOREIGN KEY (idDepartement) REFERENCES departement(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  UNIQUE KEY uk_service_departement_nom (idDepartement, nom)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE posteStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE poste (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idService INT NOT NULL,
  nom VARCHAR(100) NOT NULL,
  intitule VARCHAR(150) NULL,
  description VARCHAR(1000) NULL,
  idStatut INT NOT NULL,
  CONSTRAINT fk_poste_service FOREIGN KEY (idService) REFERENCES `service`(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_poste_statut FOREIGN KEY (idStatut) REFERENCES posteStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE employeeStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE employee (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  prenom VARCHAR(100) NOT NULL,
  matricule VARCHAR(30) NOT NULL UNIQUE,
  email VARCHAR(150) NOT NULL UNIQUE,
  telephone VARCHAR(30) NULL,
  dateEmbauche DATE NOT NULL,
  salaire DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (salaire >= 0),
  idPoste INT NOT NULL,
  idStatut INT NOT NULL,
  CONSTRAINT fk_employee_poste FOREIGN KEY (idPoste) REFERENCES poste(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_employee_statut FOREIGN KEY (idStatut) REFERENCES employeeStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `role` (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE utilisateur (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idRole INT NOT NULL,
  idEmployee INT NOT NULL UNIQUE,
  email VARCHAR(150) NOT NULL UNIQUE,
  mdp VARCHAR(255) NOT NULL,
  CONSTRAINT fk_utilisateur_role FOREIGN KEY (idRole) REFERENCES `role`(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_utilisateur_employee FOREIGN KEY (idEmployee) REFERENCES employee(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Références circulaires : les FK idChef sont ajoutées par ALTER TABLE après création d'employee
ALTER TABLE departement
  ADD CONSTRAINT fk_departement_chef FOREIGN KEY (idChef) REFERENCES employee(id)
  ON DELETE SET NULL ON UPDATE CASCADE;

ALTER TABLE `service`
  ADD CONSTRAINT fk_service_chef FOREIGN KEY (idChef) REFERENCES employee(id)
  ON DELETE SET NULL ON UPDATE CASCADE;

-- ============================================================
-- DONNÉES DE TEST RÉALISTES
-- Société fictive : SOA Technologies SARL (Antananarivo, Madagascar)
-- Mot de passe de tous les comptes de test : Pass@1234 (haché BCrypt)
-- ============================================================
SET @MDP_BCRYPT = '$2y$10$2J4I1viqDM/1mP4uVjrWzenAh0F7q5JU9ZPq7V7JB8FXjqToz4AYS';

-- Statuts de poste
INSERT INTO posteStatut (id, val, desce) VALUES
(1, 'actif', 'Poste occupé par un employé'),
(2, 'vacant', 'Poste à pourvoir'),
(3, 'suspendu', 'Poste temporairement suspendu');

-- Statuts d'employé
INSERT INTO employeeStatut (id, val, desce) VALUES
(1, 'actif', 'Employé en activité'),
(2, 'en_conge', 'Employé en congé'),
(3, 'sorti', 'Employé ayant quitté l''entreprise');

-- Rôles applicatifs
INSERT INTO `role` (id, val, desce) VALUES
(1, 'employee', 'Employé simple (consultation de ses demandes)'),
(2, 'representant_departement', 'Représentant de département : crée les demandes d''achat'),
(3, 'chef_service', 'Chef de service : supérieur hiérarchique de premier niveau'),
(4, 'magasinier', 'Magasinier : gestion du stock et vérification des demandes'),
(5, 'achat', 'Service achat : fournisseurs, proformas, bons de commande'),
(6, 'finance', 'Service finance : priorités prix/paiement et paiements'),
(7, 'chef_departement', 'Chef de département : validation hiérarchique des DA'),
(8, 'direction', 'Direction générale : médiation des priorités et approbation finale');

-- Départements
INSERT INTO departement (id, nom, description) VALUES
(1, 'Direction Générale', 'Direction et pilotage stratégique de l''entreprise'),
(2, 'Achats & Approvisionnement', 'Achats, magasin et gestion des fournisseurs'),
(3, 'Finance & Comptabilité', 'Comptabilité, trésorerie et contrôle de gestion'),
(4, 'Informatique', 'Développement logiciel, infrastructure et support'),
(5, 'Ressources Humaines', 'Recrutement, formation et gestion du personnel');

-- Services
INSERT INTO `service` (id, idDepartement, nom, description) VALUES
(1, 1, 'Secrétariat Général', 'Secrétariat et assistance de direction'),
(2, 1, 'Contrôle de Gestion', 'Suivi des indicateurs et budgets'),
(3, 2, 'Service Achats', 'Sourcing, proformas et bons de commande'),
(4, 2, 'Service Magasin', 'Réception, stockage et mouvements de stock'),
(5, 3, 'Comptabilité', 'Comptabilité générale et facturation'),
(6, 3, 'Trésorerie', 'Paiements et suivi de trésorerie'),
(7, 4, 'Développement & Projets', 'Études et développement des applications'),
(8, 4, 'Infrastructure & Réseau', 'Administration systèmes et réseaux'),
(9, 5, 'Gestion du Personnel', 'Gestion administrative du personnel'),
(10, 5, 'Formation & Développement', 'Organisation des formations internes');

-- Postes
INSERT INTO poste (id, idService, nom, intitule, description, idStatut) VALUES
(1, 1, 'Directeur Général', 'Direction générale', 'Pilotage de l''entreprise', 1),
(2, 1, 'Assistante de Direction', 'Secrétariat de direction', 'Assistance au Directeur Général', 1),
(3, 3, 'Responsable Achats', 'Responsable du service achats', 'Gestion des achats et fournisseurs', 1),
(4, 3, 'Acheteur', 'Acheteur', 'Consultation fournisseurs et suivi des commandes', 1),
(5, 4, 'Magasinier', 'Gestionnaire de stock', 'Réception et mouvements de stock', 1),
(6, 5, 'Chef Comptable', 'Responsable comptabilité', 'Supervision de la comptabilité', 1),
(7, 5, 'Comptable', 'Comptable', 'Facturation et écritures comptables', 1),
(8, 6, 'Trésorier', 'Responsable trésorerie', 'Suivi des paiements', 1),
(9, 7, 'Chef de Département Informatique', 'Chef de département', 'Encadrement du département informatique', 1),
(10, 7, 'Chef de Service Développement', 'Chef de service', 'Encadrement du service développement', 1),
(11, 7, 'Développeur Full Stack', 'Développeur', 'Conception et développement des applications', 1),
(12, 8, 'Administrateur Réseau', 'Administrateur systèmes et réseaux', 'Maintenance de l''infrastructure réseau', 1),
(13, 9, 'Responsable RH', 'Responsable ressources humaines', 'Gestion du personnel', 1),
(14, 9, 'Chargé RH', 'Chargé des ressources humaines', 'Gestion administrative et formation', 1),
(15, 10, 'Gestionnaire Formation', 'Chargé de formation', 'Organisation des sessions de formation', 2);

-- Employés
INSERT INTO employee (id, nom, prenom, matricule, email, telephone, dateEmbauche, salaire, idPoste, idStatut) VALUES
(1,  'Andrianarivo',        'Hery',   'EMP001', 'hery.andrianarivo@soatech.mg',        '+261 34 11 001 01', '2015-01-05', 3500000.00, 1,  1),
(2,  'Rakotomalala',        'Miora',  'EMP002', 'miora.rakotomalala@soatech.mg',       '+261 34 11 001 02', '2018-03-12', 1200000.00, 2,  1),
(3,  'Randriamampionona',   'Toky',   'EMP003', 'toky.randriamampionona@soatech.mg',   '+261 34 11 001 03', '2016-06-01', 2200000.00, 3,  1),
(4,  'Rasoanaivo',          'Fara',   'EMP004', 'fara.rasoanaivo@soatech.mg',          '+261 34 11 001 04', '2021-09-15', 1100000.00, 4,  1),
(5,  'Rabehasy',            'Jean',   'EMP005', 'jean.rabehasy@soatech.mg',            '+261 34 11 001 05', '2017-02-20',  900000.00, 5,  1),
(6,  'Ravelomanana',        'Lala',   'EMP006', 'lala.ravelomanana@soatech.mg',        '+261 34 11 001 06', '2014-08-10', 2400000.00, 6,  1),
(7,  'Ramanantsoa',         'Fanja',  'EMP007', 'fanja.ramanantsoa@soatech.mg',        '+261 34 11 001 07', '2020-01-15', 1300000.00, 7,  1),
(8,  'Rasolofoniaina',      'Haja',   'EMP008', 'haja.rasolofoniaina@soatech.mg',      '+261 34 11 001 08', '2019-05-06', 1500000.00, 8,  1),
(9,  'Rakotondrabe',        'Manda',  'EMP009', 'manda.rakotondrabe@soatech.mg',       '+261 34 11 001 09', '2018-11-05', 2100000.00, 10, 1),
(10, 'Andriatsiferana',     'Tiana',  'EMP010', 'tiana.andriatsiferana@soatech.mg',    '+261 34 11 001 10', '2022-07-01', 1400000.00, 11, 1),
(11, 'Razafimahatratra',    'Rija',   'EMP011', 'rija.razafimahatratra@soatech.mg',    '+261 34 11 001 11', '2021-04-12', 1350000.00, 12, 1),
(12, 'Ratsimbazafy',        'Voahangy','EMP012','voahangy.ratsimbazafy@soatech.mg',    '+261 34 11 001 12', '2016-10-03', 2300000.00, 13, 1),
(13, 'Rasoamanana',         'Lanto',  'EMP013', 'lanto.rasoamanana@soatech.mg',        '+261 34 11 001 13', '2023-02-06',  950000.00, 14, 1),
(14, 'Rakotoarisoa',        'Solofo', 'EMP014', 'solofo.rakotoarisoa@soatech.mg',      '+261 34 11 001 14', '2017-09-18', 2600000.00, 9,  1),
(15, 'Randrianasolo',       'Naina',  'EMP015', 'naina.randrianasolo@soatech.mg',      '+261 34 11 001 15', '2022-03-01', 1050000.00, 4,  2);

-- Chefs de département et de service (références circulaires)
UPDATE departement SET idChef = 1  WHERE id = 1;
UPDATE departement SET idChef = 3  WHERE id = 2;
UPDATE departement SET idChef = 6  WHERE id = 3;
UPDATE departement SET idChef = 14 WHERE id = 4;
UPDATE departement SET idChef = 12 WHERE id = 5;

UPDATE `service` SET idChef = 1  WHERE id = 1;
UPDATE `service` SET idChef = 3  WHERE id = 3;
UPDATE `service` SET idChef = 5  WHERE id = 4;
UPDATE `service` SET idChef = 6  WHERE id = 5;
UPDATE `service` SET idChef = 8  WHERE id = 6;
UPDATE `service` SET idChef = 9  WHERE id = 7;
UPDATE `service` SET idChef = 11 WHERE id = 8;
UPDATE `service` SET idChef = 12 WHERE id = 9;
-- service 2 (Contrôle de Gestion) et service 10 (Formation) : pas de chef affecté

-- Utilisateurs (mot de passe : Pass@1234)
INSERT INTO utilisateur (id, idRole, idEmployee, email, mdp) VALUES
(1,  8, 1,  'hery.andrianarivo@soatech.mg',     @MDP_BCRYPT), -- direction
(2,  5, 3,  'toky.randriamampionona@soatech.mg', @MDP_BCRYPT), -- achat
(3,  4, 5,  'jean.rabehasy@soatech.mg',         @MDP_BCRYPT), -- magasinier
(4,  6, 6,  'lala.ravelomanana@soatech.mg',     @MDP_BCRYPT), -- finance
(5,  7, 14, 'solofo.rakotoarisoa@soatech.mg',   @MDP_BCRYPT), -- chef département Informatique
(6,  2, 10, 'tiana.andriatsiferana@soatech.mg', @MDP_BCRYPT), -- représentant département Informatique
(7,  3, 9,  'manda.rakotondrabe@soatech.mg',    @MDP_BCRYPT), -- chef service Développement
(8,  2, 13, 'lanto.rasoamanana@soatech.mg',     @MDP_BCRYPT), -- représentant département RH
(9,  1, 4,  'fara.rasoanaivo@soatech.mg',       @MDP_BCRYPT), -- employé simple
(10, 7, 12, 'voahangy.ratsimbazafy@soatech.mg', @MDP_BCRYPT), -- chef département RH
(11, 6, 8,  'haja.rasolofoniaina@soatech.mg',   @MDP_BCRYPT); -- finance (trésorier)
