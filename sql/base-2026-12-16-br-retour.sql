-- ============================================================
-- Module : Bon de retour
-- Fichier : base-2026-12-16-br-retour.sql
-- Cardinalités principales :
--   bonDeReceptionDetail (1) ---- (0,n) bonDeRetour
--   (une ligne de réception peut faire l'objet de plusieurs retours partiels)
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE bonDeRetour (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBRDetail INT NOT NULL,
  date DATE NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  motif VARCHAR(500) NULL,
  CONSTRAINT fk_retour_brdetail FOREIGN KEY (idBRDetail) REFERENCES bonDeReceptionDetail(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Avoir fournisseur éventuel (si le retour porte sur une quantité déjà facturée)
CREATE TABLE avoirFournisseur (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBonDeRetour INT NOT NULL UNIQUE,
  numero VARCHAR(30) NOT NULL UNIQUE,
  date DATE NOT NULL,
  montantHT DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantHT >= 0),
  montantTVA DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantTVA >= 0),
  montantTTC DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantTTC >= 0),
  motif VARCHAR(500) NULL,
  CONSTRAINT fk_avoir_retour FOREIGN KEY (idBonDeRetour) REFERENCES bonDeRetour(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
-- Retour partiel : 1 SSD endommagé sur les 4 reçus dans BR-000001
INSERT INTO bonDeRetour (id, idBRDetail, date, quantite, motif) VALUES
(1, 3, '2026-11-27', 1, 'Produit endommagé à la réception (boîtier fissuré) – retourné au fournisseur');
