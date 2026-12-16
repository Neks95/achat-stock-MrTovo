-- ============================================================
-- Module : Bon de livraison
-- Fichier : base-2026-12-16-bl.sql
-- Cardinalités principales :
--   bonDeCommande (1) --- (0,n) bonDeLivraison
--   bonDeLivraison (1) -- (1,n) bonDeLivraisonDetail
--   article (1) --------- (0,n) bonDeLivraisonDetail
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE bonDeLivraison (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBC INT NOT NULL,
  date DATE NOT NULL,
  CONSTRAINT fk_bl_bc FOREIGN KEY (idBC) REFERENCES bonDeCommande(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE bonDeLivraisonDetail (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idBL INT NOT NULL,
  idArticle INT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  CONSTRAINT fk_bldetail_bl FOREIGN KEY (idBL) REFERENCES bonDeLivraison(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_bldetail_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
-- BC1 : deux livraisons partielles (BL1 puis BL2) ; BC2 : une livraison complète (BL3)
INSERT INTO bonDeLivraison (id, idBC, date) VALUES
(1, 1, '2026-11-25'),
(2, 1, '2026-11-28'),
(3, 2, '2026-11-27');

INSERT INTO bonDeLivraisonDetail (id, idBL, idArticle, quantite) VALUES
(1, 1, 10, 2),
(2, 1, 11, 2),
(3, 1, 15, 4),
(4, 2, 10, 2),
(5, 2, 15, 3),
(6, 3, 17, 4),
(7, 3, 21, 6);
