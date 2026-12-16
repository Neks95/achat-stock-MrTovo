-- ============================================================
-- Module : Proforma fournisseur
-- Fichier : base-2026-12-16-da-proforma.sql
-- Cardinalités principales :
--   fournisseur (1) ---- (0,n) proforma
--   demandeAchat (1) --- (0,n) proforma
--   proformaStatut (1) -- (0,n) proforma
--   proforma (1) ------- (1,n) proformaDetail
--   article (1) -------- (0,n) proformaDetail
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE fournisseur (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(150) NOT NULL UNIQUE,
  email VARCHAR(150) NULL,
  telephone VARCHAR(30) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE proformaStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE proforma (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  idFournisseur INT NOT NULL,
  idStatut INT NOT NULL,
  delaiLivraison INT NOT NULL CHECK (delaiLivraison > 0),
  delaiPaiement INT NOT NULL CHECK (delaiPaiement > 0),
  CONSTRAINT fk_proforma_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_proforma_fournisseur FOREIGN KEY (idFournisseur) REFERENCES fournisseur(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_proforma_statut FOREIGN KEY (idStatut) REFERENCES proformaStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE proformaDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idProforma INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  prix DECIMAL(15,2) NOT NULL CHECK (prix >= 0),
  CONSTRAINT fk_proformadetail_proforma FOREIGN KEY (idProforma) REFERENCES proforma(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_proformadetail_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO fournisseur (id, nom, email, telephone) VALUES
(1, 'Bureau Plus SARL',    'contact@bureauplus.mg',    '+261 34 12 345 67'),
(2, 'TechnoStore Mada',    'commercial@technostore.mg','+261 32 45 678 90'),
(3, 'Digital Import SARL', 'info@digitalimport.mg',    '+261 33 11 223 34'),
(4, 'Sodimad Fournitures', 'sodimad@sodimad.mg',       '+261 20 22 334 45');

INSERT INTO proformaStatut (id, val, desce) VALUES
(1, 'cree',   'Proforma reçu du fournisseur, non retenu'),
(2, 'choisi', 'Proforma retenu par le service achat');

-- Proformas : 4 pour DA1, 3 pour DA2, 3 pour DA3, 3 pour DA8
INSERT INTO proforma (id, idDemandeAchat, idFournisseur, idStatut, delaiLivraison, delaiPaiement) VALUES
(1,  1, 1, 1, 12, 30),
(2,  1, 2, 2, 10, 45),
(3,  1, 3, 1, 20, 60),
(4,  1, 4, 1, 18, 30),
(5,  2, 1, 1,  8, 30),
(6,  2, 2, 2,  7, 45),
(7,  2, 3, 1, 14, 60),
(8,  3, 1, 1, 15, 30),
(9,  3, 2, 2, 12, 45),
(10, 3, 3, 1, 10, 30),
(11, 8, 1, 1,  9, 30),
(12, 8, 4, 2,  7, 45),
(13, 8, 3, 1, 12, 60);

-- Détails des proformas (quantités = reliquats après vérification du stock)
INSERT INTO proformaDetail (id, idProforma, idArticle, quantite, prix) VALUES
-- Proforma 1 (Bureau Plus, DA1) : total 24 680 000
(1,  1, 10, 4, 4750000.00),
(2,  1, 11, 2,  920000.00),
(3,  1, 15, 6,  640000.00),
-- Proforma 2 (TechnoStore, DA1, choisi) : total 25 000 000
(4,  2, 10, 4, 4800000.00),
(5,  2, 11, 2,  950000.00),
(6,  2, 15, 6,  650000.00),
-- Proforma 3 (Digital Import, DA1) : total 23 920 000
(7,  3, 10, 4, 4600000.00),
(8,  3, 11, 2,  900000.00),
(9,  3, 15, 6,  620000.00),
-- Proforma 4 (Sodimad, DA1) : total 24 530 000
(10, 4, 10, 4, 4700000.00),
(11, 4, 11, 2,  930000.00),
(12, 4, 15, 6,  645000.00),
-- Proforma 5 (Bureau Plus, DA2) : total 3 060 000
(13, 5, 16, 2, 1050000.00),
(14, 5, 17, 2,  480000.00),
-- Proforma 6 (TechnoStore, DA2, choisi) : total 3 200 000
(15, 6, 16, 2, 1100000.00),
(16, 6, 17, 2,  500000.00),
-- Proforma 7 (Digital Import, DA2) : total 2 920 000
(17, 7, 16, 2,  990000.00),
(18, 7, 17, 2,  470000.00),
-- Proforma 8 (Bureau Plus, DA3) : total 860 000
(19, 8, 18, 2,  430000.00),
-- Proforma 9 (TechnoStore, DA3, choisi) : total 900 000
(20, 9, 18, 2,  450000.00),
-- Proforma 10 (Digital Import, DA3) : total 940 000
(21, 10, 18, 2, 470000.00),
-- Proforma 11 (Bureau Plus, DA8) : total 3 320 000
(22, 11, 17, 4, 470000.00),
(23, 11, 21, 6, 240000.00),
-- Proforma 12 (Sodimad, DA8, choisi) : total 3 420 000
(24, 12, 17, 4, 480000.00),
(25, 12, 21, 6, 250000.00),
-- Proforma 13 (Digital Import, DA8) : total 3 560 000
(26, 13, 17, 4, 500000.00),
(27, 13, 21, 6, 260000.00);
