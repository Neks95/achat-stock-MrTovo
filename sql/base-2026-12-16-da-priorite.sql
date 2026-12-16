-- ============================================================
-- Module : Historique des priorités de demande d'achat
-- Fichier : base-2026-12-16-da-priorite.sql
-- Cardinalités principales :
--   demandeAchat (1) ---- (0,n) historiquePriorite
--   employee (1) -------- (0,n) historiquePriorite
--   typePriorite (1) ---- (0,n) historiquePriorite
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE historiquePriorite (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemande INT NOT NULL,
  idEmployee INT NOT NULL,
  idType INT NOT NULL,
  date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  valeur VARCHAR(100) NOT NULL,
  CONSTRAINT fk_histprio_da FOREIGN KEY (idDemande) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_histprio_employee FOREIGN KEY (idEmployee) REFERENCES employee(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_histprio_type FOREIGN KEY (idType) REFERENCES typePriorite(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO historiquePriorite (id, idDemande, idEmployee, idType, date, valeur) VALUES
-- DA1 : priorités initiales (livraison par le demandeur, prix/paiement par la finance)
(1,  1, 10, 3, '2026-11-13 09:30:00', '15'),
(2,  1, 6,  1, '2026-11-14 11:00:00', '28000000'),
(3,  1, 6,  2, '2026-11-14 11:00:00', '30'),
-- DA2
(4,  2, 13, 3, '2026-11-21 09:30:00', '10'),
(5,  2, 6,  1, '2026-11-22 10:00:00', '3300000'),
(6,  2, 6,  2, '2026-11-22 10:00:00', '30'),
-- DA3 : priorités initiales puis médiation par la Direction Générale (valeurs modifiées)
(7,  3, 10, 3, '2026-11-28 09:00:00', '10'),
(8,  3, 6,  1, '2026-11-28 14:00:00', '1000000'),
(9,  3, 6,  2, '2026-11-28 14:00:00', '30'),
(10, 3, 1,  3, '2026-11-30 16:00:00', '15'),
(11, 3, 1,  1, '2026-11-30 16:00:00', '950000'),
-- DA4 : seule la priorité de livraison est saisie
(12, 4, 10, 3, '2026-12-03 09:00:00', '12'),
-- DA8
(13, 8, 13, 3, '2026-11-19 09:00:00', '10'),
(14, 8, 6,  1, '2026-11-19 14:00:00', '3600000'),
(15, 8, 6,  2, '2026-11-19 14:00:00', '30');
