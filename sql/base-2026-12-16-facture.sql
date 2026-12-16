-- ============================================================
-- Module : Facture
-- Fichier : base-2026-12-16-facture.sql
-- Cardinalités principales :
--   bonDeReception (1) --- (0,n) facture
--   factureStatut (1) ---- (0,n) facture
--   tva (1) -------------- (0,n) factureDetail (taux appliqué)
--   facture (1) ---------- (1,n) factureDetail
--   article (1) ---------- (0,n) factureDetail
--
-- Convention de montants :
--   factureDetail.prixHT  = prix unitaire hors taxes
--   factureDetail.prixTVA = montant de TVA par unité (prixHT * taux)
--   factureDetail.prixTTC = prix unitaire TTC (prixHT + prixTVA)
--   facture.montantHT     = SUM(quantite * prixHT)
--   facture.montantTVA    = SUM(quantite * prixTVA)
--   facture.montantTTC    = montantHT + montantTVA
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE tva (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE factureStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE facture (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBR INT NOT NULL,
  numero VARCHAR(30) NOT NULL UNIQUE,
  date DATE NOT NULL,
  idStatut INT NOT NULL,
  montantHT DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantHT >= 0),
  montantTVA DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantTVA >= 0),
  montantTTC DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantTTC >= 0),
  tauxTVA DECIMAL(5,2) NOT NULL DEFAULT 20,
  valideeFinance BOOLEAN NOT NULL DEFAULT FALSE,
  motifException VARCHAR(500) NULL,
  idValideurFinance INT NULL,
  dateValidation DATETIME NULL,
  CONSTRAINT fk_facture_br FOREIGN KEY (idBR) REFERENCES bonDeReception(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_facture_statut FOREIGN KEY (idStatut) REFERENCES factureStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_facture_valideur FOREIGN KEY (idValideurFinance) REFERENCES employee(id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE factureDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idFacture INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  prixHT DECIMAL(15,2) NOT NULL CHECK (prixHT >= 0),
  prixTVA DECIMAL(15,2) NOT NULL CHECK (prixTVA >= 0),
  prixTTC DECIMAL(15,2) NOT NULL CHECK (prixTTC >= 0),
  CONSTRAINT fk_facturedetail_facture FOREIGN KEY (idFacture) REFERENCES facture(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_facturedetail_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO tva (id, val, desce) VALUES
(1, '20', 'Taux de TVA standard : 20 %');

INSERT INTO factureStatut (id, val, desce) VALUES
(1, 'payee', 'Facture entièrement payée'),
(2, 'partiellement_payee', 'Facture partiellement payée'),
(3, 'impayee', 'Facture validée, en attente de paiement'),
(4, 'bloquee', 'Facture bloquée : écart détecté lors du rapprochement à trois pièces');

-- Facture 1 (BR1, payée), Facture 2 (BR2, partiellement payée), Facture 3 (BR3, impayée)
INSERT INTO facture (id, idBR, numero, date, idStatut, montantHT, montantTVA, montantTTC, tauxTVA, valideeFinance, motifException, idValideurFinance, dateValidation) VALUES
(1, 1, 'FAC000667', '2026-11-27', 1, 13450000.00, 2690000.00, 16140000.00, 20.00, TRUE, NULL, 6, '2026-11-27 15:00:00'),
(2, 2, 'FAC000668', '2026-11-30', 2, 11550000.00, 2310000.00, 13860000.00, 20.00, TRUE, NULL, 6, '2026-11-30 14:30:00'),
(3, 3, 'FAC000669', '2026-11-30', 3,  3420000.00,  684000.00,  4104000.00, 20.00, TRUE, NULL, 6, '2026-11-30 16:00:00');

INSERT INTO factureDetail (id, idFacture, idArticle, quantite, prixHT, prixTVA, prixTTC) VALUES
-- FAC000667 : quantités facturables = reçues - retournées (SSD : 4 - 1 = 3)
(1, 1, 10, 2, 4800000.00, 960000.00, 5760000.00),
(2, 1, 11, 2,  950000.00, 190000.00, 1140000.00),
(3, 1, 15, 3,  650000.00, 130000.00,  780000.00),
-- FAC000668
(4, 2, 10, 2, 4800000.00, 960000.00, 5760000.00),
(5, 2, 15, 3,  650000.00, 130000.00,  780000.00),
-- FAC000669
(6, 3, 17, 4,  480000.00,  96000.00,  576000.00),
(7, 3, 21, 6,  250000.00,  50000.00,  300000.00);
