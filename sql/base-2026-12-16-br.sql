-- ============================================================
-- Module : Bon de réception
-- Fichier : base-2026-12-16-br.sql
-- Cardinalités principales :
--   bonDeCommande (1) ---- (0,n) bonDeReception
--   bonDeLivraison (1) --- (1,1) bonDeReception  (une réception porte sur un BL)
--   bonDeReception (1) --- (1,n) bonDeReceptionDetail
--   article (1) ---------- (0,n) bonDeReceptionDetail
--   receptionStatut (1) -- (0,n) bonDeReceptionDetail
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE receptionStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bonDeReception (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBC INT NOT NULL,
  idBL INT NOT NULL,
  date DATE NOT NULL,
  CONSTRAINT fk_br_bc FOREIGN KEY (idBC) REFERENCES bonDeCommande(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_br_bl FOREIGN KEY (idBL) REFERENCES bonDeLivraison(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bonDeReceptionDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBR INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  quantiteAcceptee INT NOT NULL DEFAULT 0 CHECK (quantiteAcceptee >= 0),
  quantiteRefusee INT NOT NULL DEFAULT 0 CHECK (quantiteRefusee >= 0),
  idStatut INT NOT NULL,
  CONSTRAINT chk_brdetail_qualite CHECK (quantite = quantiteAcceptee + quantiteRefusee),
  CONSTRAINT fk_brdetail_br FOREIGN KEY (idBR) REFERENCES bonDeReception(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_brdetail_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_brdetail_statut FOREIGN KEY (idStatut) REFERENCES receptionStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO receptionStatut (id, val, desce) VALUES
(1, 'recu', 'Ligne reçue (quantité non entièrement retournée)'),
(2, 'retourne', 'Ligne entièrement retournée au fournisseur');

-- BR1 (BL1) : écran et PC conformes ; 1 SSD endommagé sur 4 (mis en quarantaine puis retourné)
-- BR2 (BL2) : reliquat du BC1
-- BR3 (BL3) : réception complète du BC2
INSERT INTO bonDeReception (id, idBC, idBL, date) VALUES
(1, 1, 1, '2026-11-26'),
(2, 1, 2, '2026-11-29'),
(3, 2, 3, '2026-11-28');

-- quantite = quantiteRecue = quantiteAcceptee + quantiteRefusee
-- BR1 / SSD : 4 reçus, 3 acceptés (disponible), 1 refusé (quarantaine puis bon de retour)
INSERT INTO bonDeReceptionDetail (id, idBR, idArticle, quantite, quantiteAcceptee, quantiteRefusee, idStatut) VALUES
(1, 1, 10, 2, 2, 0, 1),
(2, 1, 11, 2, 2, 0, 1),
(3, 1, 15, 4, 3, 1, 1),
(4, 2, 10, 2, 2, 0, 1),
(5, 2, 15, 3, 3, 0, 1),
(6, 3, 17, 4, 4, 0, 1),
(7, 3, 21, 6, 6, 0, 1);
