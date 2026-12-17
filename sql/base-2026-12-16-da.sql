-- ============================================================
-- Module : Demande d'achat + Stock
-- Fichier : base-2026-12-16-da.sql
-- Cardinalités principales :
--   article (1) ---- (0,n) stock (0,1 par typeStock)
--   typeStock (1) -- (0,n) stock
--   article (1) ---- (0,n) mvtStock ; typeMvt (1) ---- (0,n) mvtStock
--   employee (1) --- (0,n) demandeAchat ; departement (1) --- (0,n) demandeAchat
--   demandeAchat (1) ---- (1,n) demandeAchatDetail ; article (1) ---- (0,n) demandeAchatDetail
--   demandeAchat (1) ---- (1,n) historiqueStatutDa ; demandeAchatStatut (1) ---- (0,n) historiqueStatutDa
--   demandeAchat (1) ---- (1,1) priorite
--   typePriorite (1) ---- (0,n) historiquePriorite
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

-- ------------------------------------------------------------
-- Tables
-- ------------------------------------------------------------
CREATE TABLE article (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(150) NOT NULL UNIQUE,
  desce VARCHAR(1000) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE typeStock (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idArticle INT NOT NULL,
  idTypeStock INT NOT NULL,
  nbre INT NOT NULL DEFAULT 0 CHECK (nbre >= 0),
  CONSTRAINT fk_stock_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_stock_typestock FOREIGN KEY (idTypeStock) REFERENCES typeStock(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  UNIQUE KEY uk_stock_article_type (idArticle, idTypeStock)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE typeMvt (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- idTypeStock et motif ont été ajoutés pour tracer les entrées/sorties de quarantaine
CREATE TABLE mvtStock (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idTypeMvt INT NOT NULL,
  idArticle INT NOT NULL,
  idTypeStock INT NOT NULL DEFAULT 1,
  date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  nbre INT NOT NULL CHECK (nbre > 0),
  motif VARCHAR(255) NULL,
  CONSTRAINT fk_mvtstock_typemvt FOREIGN KEY (idTypeMvt) REFERENCES typeMvt(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_mvtstock_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_mvtstock_typestock FOREIGN KEY (idTypeStock) REFERENCES typeStock(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE demandeAchatStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE centreCout (
  id INT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(50) NOT NULL UNIQUE,
  libelle VARCHAR(150) NOT NULL,
  description VARCHAR(500) NULL,
  idDepartement INT NULL,
  actif BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_centrecout_departement FOREIGN KEY (idDepartement) REFERENCES departement(id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE demandeAchat (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idEmploye INT NOT NULL,
  idDepartement INT NOT NULL,
  dateSouhaitee DATE NOT NULL,
  montant DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montant >= 0),
  idCentreCout INT NOT NULL,
  justification VARCHAR(1000) NULL,
  dateCreation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_da_employe FOREIGN KEY (idEmploye) REFERENCES employee(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_da_departement FOREIGN KEY (idDepartement) REFERENCES departement(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_da_centrecout FOREIGN KEY (idCentreCout) REFERENCES centreCout(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE demandeAchatDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  quantiteLivree INT NOT NULL DEFAULT 0 CHECK (quantiteLivree >= 0 AND quantiteLivree <= quantite),
  CONSTRAINT fk_dad_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_dad_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE historiqueStatutDa (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  idStatut INT NOT NULL,
  date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  motif VARCHAR(500) NULL,
  CONSTRAINT fk_hsda_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_hsda_statut FOREIGN KEY (idStatut) REFERENCES demandeAchatStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE typePriorite (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE priorite (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL UNIQUE,
  prix DECIMAL(15,2) NULL CHECK (prix IS NULL OR prix >= 0),
  delaiPaiement INT NULL CHECK (delaiPaiement IS NULL OR delaiPaiement > 0),
  delaiLivraison INT NULL CHECK (delaiLivraison IS NULL OR delaiLivraison > 0),
  CONSTRAINT fk_priorite_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO typeStock (id, val, desce) VALUES
(1, 'disponible', 'Stock disponible à la consommation'),
(2, 'quarantaine', 'Stock en quarantaine (article suspect, endommagé ou en attente de retour)');

INSERT INTO typeMvt (id, val, desce) VALUES
(1, 'entree', 'Mouvement d''entrée en stock'),
(2, 'sortie', 'Mouvement de sortie de stock');

INSERT INTO article (id, val, desce) VALUES
(1,  'Stylo bille bleu',                    'Stylo à bille jetable, encre bleue (unité)'),
(2,  'Ramette papier A4 80g',               'Papier blanc A4 80 g/m², 500 feuilles (ramette)'),
(3,  'Cartouche encre noire HP 305',        'Cartouche d''encre noire compatible HP DeskJet (unité)'),
(4,  'Toner laser Samsung MLT-D101S',       'Toner laser noir pour imprimante Samsung (unité)'),
(5,  'Cahier 200 pages',                    'Cahier format A4, 200 pages, reliure piquée (unité)'),
(6,  'Chemise à sangle',                    'Chemise cartonnée à sangle pour classement (unité)'),
(7,  'Classeur à levier A4',                'Classeur à levier dos 8 cm (unité)'),
(8,  'Boîte d\'agraffes 24/6',              'Boîte de 1000 agraffes 24/6 (boîte)'),
(9,  'Calculatrice scientifique',           'Calculatrice scientifique collège/lycée (unité)'),
(10, 'Ordinateur portable Dell Latitude 5540', 'PC portable i5 16 Go RAM 512 Go SSD (unité)'),
(11, 'Écran 24 pouces LG',                  'Écran IPS Full HD 24 pouces (unité)'),
(12, 'Clavier USB Logitech K120',           'Clavier QWERTY filaire USB (unité)'),
(13, 'Souris optique Logitech M90',         'Souris optique filaire USB (unité)'),
(14, 'Câble réseau RJ45 Cat6 3m',           'Câble Ethernet Cat6, connecteurs RJ45, 3 mètres (unité)'),
(15, 'Disque SSD Samsung 870 EVO 1To',      'Disque SSD SATA 2,5 pouces 1 To (unité)'),
(16, 'Vidéoprojecteur Full HD Epson',       'Vidéoprojecteur 3200 lumens HDMI (unité)'),
(17, 'Paperboard mobile 90x120',            'Tableau blanc mobile sur roulettes 90 x 120 cm (unité)'),
(18, 'Switch administrable 24 ports',       'Switch Gigabit administrable 24 ports (unité)'),
(19, 'Routeur Wi-Fi professionnel',         'Routeur Wi-Fi bi-bande pour entreprise (unité)'),
(20, 'Imprimante laser couleur HP M255dw',  'Imprimante laser couleur Wi-Fi recto-verso (unité)'),
(21, 'Table modulaire de formation',        'Table pliante modulaire 140 x 60 cm (unité)');

-- Stock final (disponible + quarantaine) : cohérent avec tous les mouvements ci-dessous
INSERT INTO stock (id, idArticle, idTypeStock, nbre) VALUES
(1, 1, 1, 400), (2, 1, 2, 0),
(3, 2, 1, 90),  (4, 2, 2, 0),
(5, 3, 1, 30),  (6, 3, 2, 0),
(7, 4, 1, 15),  (8, 4, 2, 0),
(9, 5, 1, 150), (10, 5, 2, 0),
(11, 6, 1, 150), (12, 6, 2, 0),
(13, 7, 1, 80),  (14, 7, 2, 0),
(15, 8, 1, 60),  (16, 8, 2, 0),
(17, 9, 1, 25),  (18, 9, 2, 0),
(19, 10, 1, 4),  (20, 10, 2, 0),
(21, 11, 1, 2),  (22, 11, 2, 0),
(23, 12, 1, 25), (24, 12, 2, 0),
(25, 13, 1, 30), (26, 13, 2, 0),
(27, 14, 1, 50), (28, 14, 2, 0),
(29, 15, 1, 6),  (30, 15, 2, 0),
(31, 16, 1, 0),  (32, 16, 2, 0),
(33, 17, 1, 4),  (34, 17, 2, 0),
(35, 18, 1, 0),  (36, 18, 2, 0),
(37, 19, 1, 0),  (38, 19, 2, 0),
(39, 20, 1, 0),  (40, 20, 2, 0),
(41, 21, 1, 6),  (42, 21, 2, 0);

-- Journal des mouvements de stock
INSERT INTO mvtStock (id, idTypeMvt, idArticle, idTypeStock, date, nbre, motif) VALUES
-- Stock initial (inventaire d'ouverture du 02/11/2026)
(1,  1, 1,  1, '2026-11-02 08:00:00', 500, 'Stock initial (inventaire d''ouverture)'),
(2,  1, 2,  1, '2026-11-02 08:00:00', 120, 'Stock initial (inventaire d''ouverture)'),
(3,  1, 3,  1, '2026-11-02 08:00:00', 30,  'Stock initial (inventaire d''ouverture)'),
(4,  1, 4,  1, '2026-11-02 08:00:00', 15,  'Stock initial (inventaire d''ouverture)'),
(5,  1, 5,  1, '2026-11-02 08:00:00', 200, 'Stock initial (inventaire d''ouverture)'),
(6,  1, 6,  1, '2026-11-02 08:00:00', 150, 'Stock initial (inventaire d''ouverture)'),
(7,  1, 7,  1, '2026-11-02 08:00:00', 80,  'Stock initial (inventaire d''ouverture)'),
(8,  1, 8,  1, '2026-11-02 08:00:00', 60,  'Stock initial (inventaire d''ouverture)'),
(9,  1, 9,  1, '2026-11-02 08:00:00', 25,  'Stock initial (inventaire d''ouverture)'),
(10, 1, 10, 1, '2026-11-02 08:00:00', 6,   'Stock initial (inventaire d''ouverture)'),
(11, 1, 11, 1, '2026-11-02 08:00:00', 8,   'Stock initial (inventaire d''ouverture)'),
(12, 1, 12, 1, '2026-11-02 08:00:00', 25,  'Stock initial (inventaire d''ouverture)'),
(13, 1, 13, 1, '2026-11-02 08:00:00', 30,  'Stock initial (inventaire d''ouverture)'),
(14, 1, 14, 1, '2026-11-02 08:00:00', 100, 'Stock initial (inventaire d''ouverture)'),
(15, 1, 15, 1, '2026-11-02 08:00:00', 4,   'Stock initial (inventaire d''ouverture)'),
-- Vérification stock de la DA-000001 : livraison de la quantité disponible
(16, 2, 10, 1, '2026-11-12 11:00:00', 6, 'Vérification stock DA-000001 : livraison sur stock disponible'),
(17, 2, 11, 1, '2026-11-12 11:00:00', 8, 'Vérification stock DA-000001 : livraison sur stock disponible'),
(18, 2, 15, 1, '2026-11-12 11:00:00', 4, 'Vérification stock DA-000001 : livraison sur stock disponible'),
-- Réception BR-000001 (BC-000001 / BL-000001)
(19, 1, 10, 1, '2026-11-26 10:30:00', 2, 'Réception BR-000001 (BC-000001, BL-000001) : article conforme'),
(20, 1, 11, 1, '2026-11-26 10:30:00', 2, 'Réception BR-000001 (BC-000001, BL-000001) : article conforme'),
(21, 1, 15, 1, '2026-11-26 10:30:00', 3, 'Réception BR-000001 (BC-000001, BL-000001) : article conforme'),
(22, 1, 15, 2, '2026-11-26 10:30:00', 1, 'Réception BR-000001 : article endommagé mis en quarantaine'),
-- Bon de retour du produit endommagé
(23, 2, 15, 2, '2026-11-27 09:00:00', 1, 'Bon de retour BR-000001 : produit endommagé retourné au fournisseur'),
-- Vérification stock de la DA-000003 : câbles livrés sur stock disponible
(24, 2, 14, 1, '2026-11-28 10:00:00', 50, 'Vérification stock DA-000003 : livraison sur stock disponible'),
-- Réception BR-000003 (BC-000002 / BL-000003)
(25, 1, 17, 1, '2026-11-28 14:00:00', 4, 'Réception BR-000003 (BC-000002, BL-000003) : article conforme'),
(26, 1, 21, 1, '2026-11-28 14:00:00', 6, 'Réception BR-000003 (BC-000002, BL-000003) : article conforme'),
-- Réception BR-000002 (BC-000001 / BL-000002)
(27, 1, 10, 1, '2026-11-29 09:30:00', 2, 'Réception BR-000002 (BC-000001, BL-000002) : article conforme'),
(28, 1, 15, 1, '2026-11-29 09:30:00', 3, 'Réception BR-000002 (BC-000001, BL-000002) : article conforme'),
-- Vérification stock de la DA-000007 : tout est livré depuis le stock disponible
(29, 2, 1, 1, '2026-12-06 10:30:00', 100, 'Vérification stock DA-000007 : livraison sur stock disponible'),
(30, 2, 2, 1, '2026-12-06 10:30:00', 30,  'Vérification stock DA-000007 : livraison sur stock disponible'),
(31, 2, 5, 1, '2026-12-06 10:30:00', 50,  'Vérification stock DA-000007 : livraison sur stock disponible');

-- Statuts de demande d'achat
INSERT INTO demandeAchatStatut (id, val, desce) VALUES
(1, 'creee', 'Demande créée par le demandeur'),
(2, 'validee', 'Montant et besoin validés par le supérieur hiérarchique'),
(3, 'soumise', 'Offre fournisseur choisie et transmise pour approbation'),
(4, 'approuvee', 'Demande approuvée par la Direction Générale'),
(5, 'rejetee', 'Demande rejetée (hiérarchie ou Direction Générale)'),
(6, 'fini', 'Demande entièrement satisfaite (stock et/ou achat)');

INSERT INTO typePriorite (id, val, desce) VALUES
(1, 'prix', 'Prix maximum accepté pour l''achat (Ariary)'),
(2, 'paiement', 'Délai de paiement minimum souhaité (jours)'),
(3, 'livraison', 'Délai de livraison maximum accepté (jours)');

-- Centres de coût (référentiel)
INSERT INTO centreCout (id, code, libelle, description, idDepartement, actif) VALUES
(1,  'INFO-CAPEX-2026',        'Investissements informatiques 2026', 'Renouvellement du parc informatique et équipements', 4, TRUE),
(2,  'RH-FORMATION-2026',      'Formation du personnel 2026', 'Sessions de formation interne et équipements associés', 5, TRUE),
(3,  'INFO-RESEAU-2026',       'Réseau et infrastructure informatique 2026', 'Switch, câblage et équipements réseau', 4, TRUE),
(4,  'INFO-FORMATION-2026',    'Outils de formation informatique 2026', 'Équipement des salles de formation', 4, TRUE),
(5,  'RH-ACCUEIL-2026',        'Accueil des stagiaires 2026', 'Fournitures d''accueil des nouveaux stagiaires', 5, TRUE),
(6,  'INFO-EXPLOITATION-2026', 'Fonctionnement informatique 2026', 'Imprimantes et consommables d''exploitation', 4, TRUE),
(7,  'RH-FONCTIONNEMENT-2026', 'Fonctionnement courant RH 2026', 'Fournitures de bureau du service RH', 5, TRUE),
(8,  'DG-FONCTIONNEMENT-2026', 'Fonctionnement Direction Générale 2026', 'Dépenses courantes de la Direction Générale', 1, TRUE),
(9,  'FIN-EXPLOITATION-2026',  'Fonctionnement Finance 2026', 'Dépenses courantes du service Finance', 3, TRUE),
(10, 'ACHATS-LOGISTIQUE-2026', 'Fonctionnement Achats & Logistique 2026', 'Dépenses courantes Achats et Magasin', 2, TRUE);

-- Demandes d'achat (8 scénarios couvrant tous les statuts)
INSERT INTO demandeAchat (id, idEmploye, idDepartement, dateSouhaitee, montant, idCentreCout, justification, dateCreation) VALUES
(1, 10, 4, '2026-12-10', 30000000.00, 1, 'Renouvellement du parc informatique : postes de travail pour les nouveaux développeurs, écrans supplémentaires et disques SSD de migration.', '2026-11-10 09:00:00'),
(2, 13, 5, '2026-12-15',  3200000.00, 2, 'Équipement et fournitures pour l''organisation des sessions de formation interne.', '2026-11-20 10:00:00'),
(3, 10, 4, '2026-12-20',  1400000.00, 3, 'Mise à niveau du réseau du service informatique : switch administrable et câbles RJ45.', '2026-11-26 08:45:00'),
(4, 10, 4, '2026-12-22',  2000000.00, 4, 'Équipement de salle de formation : paperboards mobiles et vidéoprojecteur.', '2026-12-02 09:30:00'),
(5, 13, 5, '2026-12-28',   750000.00, 5, 'Fournitures diverses pour l''accueil des nouveaux stagiaires.', '2026-12-10 11:20:00'),
(6, 10, 4, '2026-12-18',  4500000.00, 6, 'Achat de 5 imprimantes laser couleur pour le service informatique.', '2026-12-04 10:00:00'),
(7, 13, 5, '2026-12-08',   500000.00, 7, 'Fournitures de bureau pour le service RH (stock disponible).', '2026-12-05 09:00:00'),
(8, 13, 5, '2026-12-02',  3600000.00, 2, 'Mobilier et équipement pour la nouvelle salle de formation du personnel.', '2026-11-18 09:00:00');

INSERT INTO demandeAchatDetail (id, idDemandeAchat, idArticle, quantite, quantiteLivree) VALUES
(1,  1, 10, 10,  6),
(2,  1, 11, 10,  8),
(3,  1, 15, 10,  4),
(4,  2, 16,  2,  0),
(5,  2, 17,  2,  0),
(6,  3, 18,  2,  0),
(7,  3, 14, 50, 50),
(8,  4, 17,  3,  0),
(9,  4, 16,  1,  0),
(10, 5,  6, 50,  0),
(11, 5,  8, 10,  0),
(12, 6, 20,  5,  0),
(16, 8, 17,  4,  0),
(17, 8, 21,  6,  0),
(13, 7,  1,100,100),
(14, 7,  2, 30, 30),
(15, 7,  5, 50, 50);

INSERT INTO historiqueStatutDa (id, idDemandeAchat, idStatut, date, motif) VALUES
-- DA-000001 : cycle complet -> fini
(1,  1, 1, '2026-11-10 09:00:00', NULL),
(2,  1, 2, '2026-11-11 10:15:00', 'Besoin conforme au plan d''investissement 2026'),
(3,  1, 3, '2026-11-16 14:30:00', 'Offre TechnoStore Mada retenue (offre recommandée, score 0,9284)'),
(4,  1, 4, '2026-11-17 10:00:00', 'Budget validé par la Direction Générale'),
(5,  1, 6, '2026-11-29 16:00:00', 'Toutes les lignes de la DA ont été livrées (stock et achat)'),
-- DA-000002 : approuvée, en attente de bon de commande
(6,  2, 1, '2026-11-20 10:00:00', NULL),
(7,  2, 2, '2026-11-21 09:00:00', 'Demande conforme au plan de formation'),
(8,  2, 3, '2026-11-24 15:00:00', 'Offre TechnoStore Mada retenue (offre recommandée, score 0,9063)'),
(9,  2, 4, '2026-11-25 11:30:00', 'Approuvé par la Direction Générale'),
-- DA-000003 : soumise, en attente d'approbation direction
(10, 3, 1, '2026-11-26 08:45:00', NULL),
(11, 3, 2, '2026-11-27 10:00:00', 'Besoin technique justifié'),
(12, 3, 3, '2026-12-01 09:15:00', 'Offre TechnoStore Mada retenue (offre recommandée, score 0,9278)'),
-- DA-000004 : validée, priorités partiellement saisies
(13, 4, 1, '2026-12-02 09:30:00', NULL),
(14, 4, 2, '2026-12-03 08:30:00', 'Validée – urgence formation'),
-- DA-000005 : créée, en attente de validation
(15, 5, 1, '2026-12-10 11:20:00', NULL),
-- DA-000006 : rejetée
(16, 6, 1, '2026-12-04 10:00:00', NULL),
(17, 6, 5, '2026-12-05 14:00:00', 'Doublon avec le projet d''équipement 2027 – demande rejetée'),
-- DA-000007 : finie uniquement par le stock
(18, 7, 1, '2026-12-05 09:00:00', NULL),
(19, 7, 2, '2026-12-05 15:00:00', 'Besoin courant validé'),
(20, 7, 6, '2026-12-06 10:30:00', 'Tous les articles sont livrés depuis le stock disponible'),
-- DA-000008 : cycle complet -> fini
(21, 8, 1, '2026-11-18 09:00:00', NULL),
(22, 8, 2, '2026-11-18 14:00:00', 'Plan de formation 2026 validé'),
(23, 8, 3, '2026-11-21 11:00:00', 'Offre Sodimad Fournitures retenue (offre recommandée, score 0,9354)'),
(24, 8, 4, '2026-11-22 10:00:00', 'Approuvé par la Direction Générale'),
(25, 8, 6, '2026-11-28 15:00:00', 'BC soldé et réception complète');

-- Priorités des demandes d'achat (NULL = non encore renseignées)
INSERT INTO priorite (id, idDemandeAchat, prix, delaiPaiement, delaiLivraison) VALUES
(1, 1, 28000000.00, 30,   15),
(2, 2,  3300000.00, 30,   10),
(3, 3,   950000.00, 30,   15),
(4, 4,        NULL, NULL, 12),
(5, 5,        NULL, NULL, NULL),
(6, 6,        NULL, NULL, NULL),
(7, 7,        NULL, NULL, NULL),
(8, 8,  3600000.00, 30,   10);
