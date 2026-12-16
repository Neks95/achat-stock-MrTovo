-- ============================================================
-- Module : Bon de commande
-- Fichier : base-2026-12-16-bc.sql
-- Cardinalités principales :
--   demandeAchat (1) ---- (0,n) bonDeCommande
--   fournisseur (1) ----- (0,n) bonDeCommande
--   proforma (1) -------- (0,1) bonDeCommande
--   bonDeCommandeStatut (1) -- (0,n) bonDeCommande
--   bonDeCommande (1) --- (1,n) bonDeCommandeDetail
--   article (1) --------- (0,n) bonDeCommandeDetail
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE bonDeCommandeStatut (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bonDeCommande (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  idFournisseur INT NOT NULL,
  idProforma INT NOT NULL,
  idStatut INT NOT NULL,
  date DATE NOT NULL,
  CONSTRAINT fk_bc_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_bc_fournisseur FOREIGN KEY (idFournisseur) REFERENCES fournisseur(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_bc_proforma FOREIGN KEY (idProforma) REFERENCES proforma(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_bc_statut FOREIGN KEY (idStatut) REFERENCES bonDeCommandeStatut(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bonDeCommandeDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBC INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  prix DECIMAL(15,2) NOT NULL CHECK (prix >= 0),
  CONSTRAINT fk_bcdetail_bc FOREIGN KEY (idBC) REFERENCES bonDeCommande(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_bcdetail_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO bonDeCommandeStatut (id, val, desce) VALUES
(1, 'en_attente', 'Bon de commande créé, en attente de livraison'),
(2, 'partiellement_recu', 'Une partie seulement des articles a été reçue'),
(3, 'solde', 'Toutes les quantités commandées ont été reçues');

-- BC1 (DA1, soldé), BC2 (DA8, soldé), BC3 (DA2, en attente)
INSERT INTO bonDeCommande (id, idDemandeAchat, idFournisseur, idProforma, idStatut, date) VALUES
(1, 1, 2, 2,  3, '2026-11-18'),
(2, 8, 4, 12, 3, '2026-11-24'),
(3, 2, 2, 6,  1, '2026-11-26');

INSERT INTO bonDeCommandeDetail (id, idBC, idArticle, quantite, prix) VALUES
-- BC1 : total 25 000 000
(1, 1, 10, 4, 4800000.00),
(2, 1, 11, 2,  950000.00),
(3, 1, 15, 6,  650000.00),
-- BC2 : total 3 420 000
(4, 2, 17, 4,  480000.00),
(5, 2, 21, 6,  250000.00),
-- BC3 : total 3 200 000 (en attente)
(6, 3, 16, 2, 1100000.00),
(7, 3, 17, 2,  500000.00);
