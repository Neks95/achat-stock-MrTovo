-- ============================================================
-- Module : Journal d'audit / Historique global
-- Fichier : base-2026-12-16-audit.sql
-- Traçabilité : qui ? quand ? quoi ? état avant / après ?
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

CREATE TABLE auditLog (
  id INT AUTO_INCREMENT PRIMARY KEY,
  dateAction DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  idUtilisateur INT NULL,
  idEmploye INT NULL,
  roleVal VARCHAR(50) NULL,
  action VARCHAR(80) NOT NULL,
  entite VARCHAR(80) NULL,
  idEntite INT NULL,
  reference VARCHAR(80) NULL,
  libelle VARCHAR(500) NULL,
  etatAvant VARCHAR(120) NULL,
  etatApres VARCHAR(120) NULL,
  details VARCHAR(1000) NULL,
  CONSTRAINT fk_audit_utilisateur FOREIGN KEY (idUtilisateur) REFERENCES utilisateur(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_audit_employe FOREIGN KEY (idEmploye) REFERENCES employee(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  INDEX idx_audit_date (dateAction),
  INDEX idx_audit_action (action),
  INDEX idx_audit_entite (entite),
  INDEX idx_audit_reference (reference)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DONNÉES DE TEST (cohérentes avec l'historique métier existant)
-- ============================================================
INSERT INTO auditLog (id, dateAction, idUtilisateur, idEmploye, roleVal, action, entite, idEntite, reference, libelle, etatAvant, etatApres, details) VALUES
(1,  '2026-11-10 09:00:00', 6,  10, 'representant_departement', 'CREATION_DA', 'DemandeAchat', 1, 'DA-000001', 'Création de la demande d''achat DA-000001', NULL, 'creee', 'Montant estimé 30 000 000 Ar ; centre de coût INFO-CAPEX-2026'),
(2,  '2026-11-11 10:15:00', 5,  14, 'chef_departement', 'VALIDATION_HIERARCHIQUE', 'DemandeAchat', 1, 'DA-000001', 'Validation hiérarchique de DA-000001', 'creee', 'validee', 'Motif : Besoin conforme au plan d''investissement 2026'),
(3,  '2026-11-12 11:00:00', 3,  5,  'magasinier', 'VERIFICATION_STOCK', 'DemandeAchat', 1, 'DA-000001', 'Vérification du stock pour DA-000001', 'validee', 'validee', '6 PC portables, 8 écrans et 4 SSD livrés depuis le stock disponible ; reliquat transmis aux fournisseurs'),
(4,  '2026-11-13 09:30:00', 6,  10, 'representant_departement', 'PRIORITE_LIVRAISON', 'DemandeAchat', 1, 'DA-000001', 'Priorité de livraison de DA-000001', NULL, '15 jours', 'Délai de livraison maximum accepté'),
(5,  '2026-11-14 11:00:00', 4,  6,  'finance', 'PRIORITE_PRIX_PAIEMENT', 'DemandeAchat', 1, 'DA-000001', 'Priorités prix et paiement de DA-000001', NULL, '28 000 000 Ar / 30 jours', 'Confirmation de la disponibilité budgétaire'),
(6,  '2026-11-16 14:30:00', 2,  3,  'achat', 'CREATION_PROFORMA', 'Proforma', 2, 'PF-000002', 'Création du proforma PF-000002 (TechnoStore Mada)', NULL, 'cree', 'DA-000001 ; total 25 000 000 Ar ; délais 10 j / 45 j'),
(7,  '2026-11-16 14:30:00', 2,  3,  'achat', 'CHOIX_PROFORMA', 'Proforma', 2, 'PF-000002', 'Choix du proforma PF-000002', 'cree', 'choisi', 'Offre recommandée (score 0,9284)'),
(8,  '2026-11-16 14:30:00', 2,  3,  'achat', 'SOUMISSION_DA', 'DemandeAchat', 1, 'DA-000001', 'Soumission de DA-000001 pour approbation', 'validee', 'soumise', 'Offre TechnoStore Mada retenue'),
(9,  '2026-11-17 10:00:00', 1,  1,  'direction', 'APPROBATION_DA', 'DemandeAchat', 1, 'DA-000001', 'Approbation finale de DA-000001', 'soumise', 'approuvee', 'Budget validé par la Direction Générale'),
(10, '2026-11-18 09:00:00', 2,  3,  'achat', 'CREATION_BC', 'BonDeCommande', 1, 'BC-000001', 'Création du bon de commande BC-000001', NULL, 'en_attente', 'Fournisseur TechnoStore Mada ; DA-000001 ; total 25 000 000 Ar'),
(11, '2026-11-25 10:00:00', 3,  5,  'magasinier', 'CREATION_BL', 'BonDeLivraison', 1, 'BL-000001', 'Création du bon de livraison BL-000001', NULL, 'cree', 'BC-000001 : 2 PC, 2 écrans, 4 SSD'),
(12, '2026-11-26 10:30:00', 3,  5,  'magasinier', 'CREATION_BR', 'BonDeReception', 1, 'BR-000001', 'Réception BR-000001', NULL, 'recu', 'BC-000001 / BL-000001 : 2 PC acceptés, 2 écrans acceptés, 4 SSD reçus dont 3 acceptés et 1 refusé en quarantaine'),
(13, '2026-11-26 10:30:00', 3,  5,  'magasinier', 'CHANGEMENT_STATUT_BC', 'BonDeCommande', 1, 'BC-000001', 'Statut du bon de commande BC-000001', 'en_attente', 'partiellement_recu', 'Réception partielle BR-000001'),
(14, '2026-11-27 09:00:00', 3,  5,  'magasinier', 'CREATION_BON_RETOUR', 'BonDeRetour', 1, 'RT-000001', 'Bon de retour RT-000001 (BR-000001)', NULL, 'retourne partiel', '1 SSD endommagé retourné au fournisseur (sortie de quarantaine)'),
(15, '2026-11-27 15:00:00', 4,  6,  'finance', 'CREATION_FACTURE', 'Facture', 1, 'FAC000667', 'Création de la facture FAC000667', NULL, 'impayee', 'BR-000001 ; HT 13 450 000 Ar ; TVA 2 690 000 Ar ; TTC 16 140 000 Ar ; rapprochement conforme'),
(16, '2026-11-28 14:00:00', 3,  5,  'magasinier', 'CREATION_BR', 'BonDeReception', 3, 'BR-000003', 'Réception BR-000003', NULL, 'recu', 'BC-000002 / BL-000003 : 4 paperboards et 6 tables acceptés'),
(17, '2026-11-28 14:00:00', 3,  5,  'magasinier', 'CHANGEMENT_STATUT_BC', 'BonDeCommande', 2, 'BC-000002', 'Statut du bon de commande BC-000002', 'en_attente', 'solde', 'Réception complète BR-000003'),
(18, '2026-11-29 09:30:00', 3,  5,  'magasinier', 'CREATION_BR', 'BonDeReception', 2, 'BR-000002', 'Réception BR-000002', NULL, 'recu', 'BC-000001 / BL-000002 : 2 PC et 3 SSD acceptés'),
(19, '2026-11-29 09:30:00', 3,  5,  'magasinier', 'CHANGEMENT_STATUT_BC', 'BonDeCommande', 1, 'BC-000001', 'Statut du bon de commande BC-000001', 'partiellement_recu', 'solde', 'Réception complète : quantités acceptées nettes = quantités commandées'),
(20, '2026-11-29 09:30:00', 3,  5,  'magasinier', 'CLOTURE_DA', 'DemandeAchat', 1, 'DA-000001', 'Clôture de DA-000001', 'approuvee', 'fini', 'BC-000001 soldé et réception complète'),
(21, '2026-11-30 14:30:00', 4,  6,  'finance', 'CREATION_FACTURE', 'Facture', 2, 'FAC000668', 'Création de la facture FAC000668', NULL, 'impayee', 'BR-000002 ; HT 11 550 000 Ar ; TVA 2 310 000 Ar ; TTC 13 860 000 Ar ; rapprochement conforme'),
(22, '2026-11-30 16:00:00', 4,  6,  'finance', 'CREATION_FACTURE', 'Facture', 3, 'FAC000669', 'Création de la facture FAC000669', NULL, 'impayee', 'BR-000003 ; HT 3 420 000 Ar ; TVA 684 000 Ar ; TTC 4 104 000 Ar ; rapprochement conforme'),
(23, '2026-12-01 10:00:00', 4,  6,  'finance', 'CREATION_PAIEMENT', 'Paiement', 1, 'PAY-000001', 'Paiement PAY-000001 de la facture FAC000667', 'impayee', 'partiellement_payee', 'Virement bancaire 10 000 000 Ar ; reste 6 140 000 Ar'),
(24, '2026-12-05 10:00:00', 4,  6,  'finance', 'CREATION_PAIEMENT', 'Paiement', 2, 'PAY-000002', 'Paiement PAY-000002 de la facture FAC000667', 'partiellement_payee', 'payee', 'Chèque 6 140 000 Ar ; facture soldée'),
(25, '2026-12-06 10:30:00', 3,  5,  'magasinier', 'VERIFICATION_STOCK', 'DemandeAchat', 7, 'DA-000007', 'Vérification du stock pour DA-000007', 'validee', 'fini', 'Tous les articles livrés depuis le stock disponible'),
(26, '2026-12-10 10:00:00', 4,  6,  'finance', 'CREATION_PAIEMENT', 'Paiement', 3, 'PAY-000003', 'Paiement PAY-000003 de la facture FAC000668', 'impayee', 'partiellement_payee', 'Mobile money 5 000 000 Ar ; reste 8 860 000 Ar'),
(27, '2026-12-10 11:20:00', 8,  13, 'representant_departement', 'CREATION_DA', 'DemandeAchat', 5, 'DA-000005', 'Création de la demande d''achat DA-000005', NULL, 'creee', 'Montant estimé 750 000 Ar ; centre de coût RH-ACCUEIL-2026'),
(28, '2026-12-15 08:05:00', 1,  1,  'direction', 'CONNEXION', 'Utilisateur', 1, 'hery.andrianarivo@soatech.mg', 'Connexion réussie', NULL, NULL, 'Session ouverte'),
(29, '2026-12-16 08:12:00', 2,  3,  'achat', 'CONNEXION', 'Utilisateur', 2, 'toky.randriamampionona@soatech.mg', 'Connexion réussie', NULL, NULL, 'Session ouverte'),
(30, '2026-12-16 08:20:00', 4,  6,  'finance', 'CONNEXION', 'Utilisateur', 4, 'lala.ravelomanana@soatech.mg', 'Connexion réussie', NULL, NULL, 'Session ouverte');
