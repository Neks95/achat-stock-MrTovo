-- ============================================================
-- Module : Workflow d'approbation, seuils et paramètres
-- Fichier : base-2026-12-16-workflow.sql
-- Cardinalités principales :
--   demandeAchat (1) ---- (0,n) approvalStep
--   employee (1) -------- (0,n) approvalStep (approbateur)
--   seuilApprobation : niveaux N1/N2/N3 configurables (montantMax NULL = illimité)
--   parametre : politique (cumul des validations, tolérances 3-way match)
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE seuilApprobation (
  id INT AUTO_INCREMENT PRIMARY KEY,
  niveau INT NOT NULL UNIQUE,
  libelle VARCHAR(100) NOT NULL,
  montantMax DECIMAL(15,2) NULL CHECK (montantMax IS NULL OR montantMax >= 0),
  actif BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE approvalStep (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  niveau INT NOT NULL,
  idApprobateur INT NOT NULL,
  decision VARCHAR(20) NOT NULL CHECK (decision IN ('approuve', 'rejete')),
  dateDecision DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  motif VARCHAR(500) NULL,
  CONSTRAINT fk_approval_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_approval_employe FOREIGN KEY (idApprobateur) REFERENCES employee(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  UNIQUE KEY uk_approval_da_niveau (idDemandeAchat, niveau)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE parametre (
  cle VARCHAR(100) PRIMARY KEY,
  valeur VARCHAR(255) NOT NULL,
  desce VARCHAR(500) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST
-- ============================================================
INSERT INTO seuilApprobation (id, niveau, libelle, montantMax, actif) VALUES
(1, 1, 'N1 - Validation de proximité', 1000000.00, TRUE),
(2, 2, 'N2 - Validation départementale', 5000000.00, TRUE),
(3, 3, 'N3 - Direction Générale (au-delà de 5 000 000 Ar)', NULL, TRUE);

INSERT INTO parametre (cle, valeur, desce) VALUES
('approbation_cumulative', 'true', 'Les validations des niveaux inférieurs sont cumulatives'),
('tolerance_prix_pct', '2', 'Tolérance d''écart de prix unitaire facture vs bon de commande (en %)'),
('tolerance_quantite_pct', '0', 'Tolérance d''écart de quantité facturée vs acceptée (en %)');

-- Historique des validations (workflow d'approbation)
-- DA1 (30M -> N1,N2,N3) : validée hiérarchiquement puis approuvée direction
INSERT INTO approvalStep (id, idDemandeAchat, niveau, idApprobateur, decision, dateDecision, motif) VALUES
(1, 1, 1, 9,  'approuve', '2026-11-11 10:15:00', 'Validation N1 - besoin conforme'),
(2, 1, 2, 14, 'approuve', '2026-11-11 10:15:00', 'Validation N2 - plan d''investissement 2026'),
(3, 1, 3, 1,  'approuve', '2026-11-17 10:00:00', 'Approbation finale - budget validé'),
-- DA2 (3,2M -> N1,N2)
(4, 2, 1, 12, 'approuve', '2026-11-21 09:00:00', 'Validation N1 - plan de formation'),
(5, 2, 2, 1,  'approuve', '2026-11-25 11:30:00', 'Approbation finale - approuvé'),
-- DA3 (1,4M -> N1,N2) : soumise, N2 en attente
(6, 3, 1, 14, 'approuve', '2026-11-27 10:00:00', 'Validation N1 - besoin technique justifié'),
-- DA4 (2M -> N1,N2) : N1 validé, N2 en attente
(7, 4, 1, 14, 'approuve', '2026-12-03 08:30:00', 'Validation N1 - urgence formation'),
-- DA6 (4,5M -> N1,N2) : rejetée à la validation hiérarchique
(8, 6, 1, 14, 'rejete', '2026-12-05 14:00:00', 'Doublon avec le projet d''équipement 2027'),
-- DA8 (3,6M -> N1,N2)
(9,  8, 1, 12, 'approuve', '2026-11-18 14:00:00', 'Validation N1 - plan de formation 2026'),
(10, 8, 2, 1,  'approuve', '2026-11-22 10:00:00', 'Approbation finale - approuvé');
