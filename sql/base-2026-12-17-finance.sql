-- ============================================================
-- Module : Suivi financier — budgets prévisionnels par département
-- Fichier : base-2026-12-17-finance.sql
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE budgetDepartement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDepartement INT NOT NULL,
  annee INT NOT NULL,
  montantPrevisionnel DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (montantPrevisionnel >= 0),
  CONSTRAINT fk_budget_departement FOREIGN KEY (idDepartement) REFERENCES departement(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  UNIQUE KEY uk_budget_departement_annee (idDepartement, annee)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Budgets prévisionnels 2026 par département
INSERT INTO budgetDepartement (id, idDepartement, annee, montantPrevisionnel) VALUES
(1, 1, 2026, 12000000.00),
(2, 2, 2026,  8000000.00),
(3, 3, 2026,  7000000.00),
(4, 4, 2026, 45000000.00),
(5, 5, 2026, 10000000.00);
