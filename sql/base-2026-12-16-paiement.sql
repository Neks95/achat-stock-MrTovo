-- ============================================================
-- Module : Paiement
-- Fichier : base-2026-12-16-paiement.sql
-- Cardinalités principales :
--   facture (1) -------- (0,n) paiement
--   typePaiement (1) --- (0,n) paiement
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE typePaiement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  val VARCHAR(50) NOT NULL UNIQUE,
  desce VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE paiement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idFacture INT NOT NULL,
  date DATE NOT NULL,
  montant DECIMAL(15,2) NOT NULL CHECK (montant > 0),
  idTypePaiement INT NOT NULL,
  CONSTRAINT fk_paiement_facture FOREIGN KEY (idFacture) REFERENCES facture(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_paiement_type FOREIGN KEY (idTypePaiement) REFERENCES typePaiement(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO typePaiement (id, val, desce) VALUES
(1, 'espece', 'Paiement en espèces'),
(2, 'carte', 'Paiement par carte bancaire'),
(3, 'virement', 'Virement bancaire'),
(4, 'cheque', 'Paiement par chèque'),
(5, 'mobile_money', 'Paiement mobile (MVola / Orange Money)');

-- FAC000667 : 10 000 000 + 6 140 000 = 16 140 000 => payée
-- FAC000668 : 5 000 000 sur 13 860 000 => partiellement payée (reste 8 860 000)
-- FAC000669 : aucun paiement => impayée
INSERT INTO paiement (id, idFacture, date, montant, idTypePaiement) VALUES
(1, 1, '2026-12-01', 10000000.00, 3),
(2, 1, '2026-12-05',  6140000.00, 4),
(3, 2, '2026-12-10',  5000000.00, 5);
