-- ============================================================
-- Module : Notifications internes
-- Fichier : base-2026-12-17-notifications.sql
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE notification (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idUtilisateur INT NOT NULL,
  type VARCHAR(50) NOT NULL,
  titre VARCHAR(200) NOT NULL,
  message VARCHAR(500) NULL,
  lien VARCHAR(255) NULL,
  reference VARCHAR(80) NULL,
  lu BOOLEAN NOT NULL DEFAULT FALSE,
  dateCreation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notification_utilisateur FOREIGN KEY (idUtilisateur) REFERENCES utilisateur(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  INDEX idx_notification_user_lu (idUtilisateur, lu),
  INDEX idx_notification_date (dateCreation)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quelques notifications de démonstration
INSERT INTO notification (id, idUtilisateur, type, titre, message, lien, reference, lu, dateCreation) VALUES
(1, 6, 'DA_CLOTUREE', 'Demande DA-000001 clôturée', 'Le bon de commande BC-000001 est soldé : la DA-000001 est terminée.', '/da/1', 'DA-000001', TRUE, '2026-11-29 16:00:00'),
(2, 1, 'APPROBATION_ATTENTE', 'DA-000003 en attente d''approbation', 'L''offre TechnoStore Mada a été retenue pour DA-000003 : décision finale attendue.', '/da/3/approbation', 'DA-000003', FALSE, '2026-12-01 09:15:00'),
(3, 2, 'RELIQUAT_A_CONSULTER', 'Reliquat à consulter pour DA-000004', 'La vérification du stock laisse un reliquat à consulter auprès des fournisseurs (proformas).', '/da/4', 'DA-000004', FALSE, '2026-12-03 09:00:00'),
(4, 3, 'STOCK_A_VERIFIER', 'DA-000004 validée : vérification du stock attendue', 'La DA-000004 a été validée hiérarchiquement et attend la vérification du stock.', '/da/4', 'DA-000004', FALSE, '2026-12-03 09:00:00'),
(5, 4, 'FACTURE_IMPAYEE', 'Facture FAC000669 impayée', 'La facture FAC000669 (4 104 000 Ar TTC) est validée finance et en attente de règlement.', '/facture/3', 'FAC000669', FALSE, '2026-11-30 16:00:00');
