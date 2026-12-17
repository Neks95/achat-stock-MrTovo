-- ============================================================
-- Évolution : proposition automatique de prix, produits hors catalogue,
-- validation achat et catalogue articles
-- Fichier : base-2026-12-17-evolution-achat.sql
-- ============================================================
SET NAMES utf8mb4;
USE achat_stock;

-- ------------------------------------------------------------
-- Catégories d'articles (utilisées pour l'estimation de prix)
-- ------------------------------------------------------------
CREATE TABLE categorieArticle (
  id INT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(30) NOT NULL UNIQUE,
  libelle VARCHAR(120) NOT NULL,
  uniteDefaut VARCHAR(30) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO categorieArticle (id, code, libelle, uniteDefaut) VALUES
(1, 'INFO_PERIPH', 'Ordinateurs & périphériques', 'pièce'),
(2, 'INFO_RESEAU', 'Composants & réseau', 'pièce'),
(3, 'FOURNITURES', 'Fournitures de bureau', 'pièce'),
(4, 'MOBILIER', 'Mobilier & formation', 'pièce');

-- ------------------------------------------------------------
-- Extension de la table article
-- ------------------------------------------------------------
ALTER TABLE article
  ADD COLUMN codeArticle VARCHAR(30) NULL,
  ADD COLUMN designationNormalisee VARCHAR(200) NULL,
  ADD COLUMN idCategorie INT NULL,
  ADD COLUMN unite VARCHAR(30) NULL DEFAULT 'pièce',
  ADD COLUMN caracteristiques VARCHAR(1000) NULL,
  ADD COLUMN prixReference DECIMAL(15,2) NULL CHECK (prixReference IS NULL OR prixReference >= 0),
  ADD COLUMN sourcePrixReference VARCHAR(30) NULL,
  ADD COLUMN dateDernierPrix DATETIME NULL,
  ADD COLUMN actif BOOLEAN NOT NULL DEFAULT TRUE,
  ADD UNIQUE KEY uk_article_codeArticle (codeArticle),
  ADD UNIQUE KEY uk_article_designationNormalisee (designationNormalisee),
  ADD CONSTRAINT fk_article_categorie FOREIGN KEY (idCategorie) REFERENCES categorieArticle(id)
    ON DELETE SET NULL ON UPDATE CASCADE;

UPDATE article SET codeArticle = CONCAT('ART-', LPAD(id, 6, '0'));

UPDATE article SET designationNormalisee = 'stylo bille bleu', idCategorie = 3, unite = 'pièce' WHERE id = 1;
UPDATE article SET designationNormalisee = 'ramette papier a4 80g', idCategorie = 3, unite = 'ramette' WHERE id = 2;
UPDATE article SET designationNormalisee = 'cartouche encre noire hp 305', idCategorie = 3, unite = 'pièce' WHERE id = 3;
UPDATE article SET designationNormalisee = 'toner laser samsung mlt d101s', idCategorie = 3, unite = 'pièce' WHERE id = 4;
UPDATE article SET designationNormalisee = 'cahier 200 pages', idCategorie = 3, unite = 'pièce' WHERE id = 5;
UPDATE article SET designationNormalisee = 'chemise a sangle', idCategorie = 3, unite = 'pièce' WHERE id = 6;
UPDATE article SET designationNormalisee = 'classeur a levier a4', idCategorie = 3, unite = 'pièce' WHERE id = 7;
UPDATE article SET designationNormalisee = 'boite d agraffes 24 6', idCategorie = 3, unite = 'boîte' WHERE id = 8;
UPDATE article SET designationNormalisee = 'calculatrice scientifique', idCategorie = 3, unite = 'pièce' WHERE id = 9;
UPDATE article SET designationNormalisee = 'ordinateur portable dell latitude 5540', idCategorie = 1, unite = 'pièce' WHERE id = 10;
UPDATE article SET designationNormalisee = 'ecran 24 pouces lg', idCategorie = 1, unite = 'pièce' WHERE id = 11;
UPDATE article SET designationNormalisee = 'clavier usb logitech k120', idCategorie = 2, unite = 'pièce' WHERE id = 12;
UPDATE article SET designationNormalisee = 'souris optique logitech m90', idCategorie = 2, unite = 'pièce' WHERE id = 13;
UPDATE article SET designationNormalisee = 'cable reseau rj45 cat6 3m', idCategorie = 2, unite = 'pièce' WHERE id = 14;
UPDATE article SET designationNormalisee = 'disque ssd samsung 870 evo 1to', idCategorie = 2, unite = 'pièce' WHERE id = 15;
UPDATE article SET designationNormalisee = 'videoprojecteur full hd epson', idCategorie = 1, unite = 'pièce' WHERE id = 16;
UPDATE article SET designationNormalisee = 'paperboard mobile 90x120', idCategorie = 4, unite = 'pièce' WHERE id = 17;
UPDATE article SET designationNormalisee = 'switch administrable 24 ports', idCategorie = 2, unite = 'pièce' WHERE id = 18;
UPDATE article SET designationNormalisee = 'routeur wi fi professionnel', idCategorie = 2, unite = 'pièce' WHERE id = 19;
UPDATE article SET designationNormalisee = 'imprimante laser couleur hp m255dw', idCategorie = 1, unite = 'pièce' WHERE id = 20;
UPDATE article SET designationNormalisee = 'table modulaire de formation', idCategorie = 4, unite = 'pièce' WHERE id = 21;

-- Prix de référence issus des bons de commande existants (données disponibles)
UPDATE article SET prixReference = 4800000.00, sourcePrixReference = 'BC', dateDernierPrix = '2026-11-18 09:00:00' WHERE id = 10;
UPDATE article SET prixReference = 950000.00,  sourcePrixReference = 'BC', dateDernierPrix = '2026-11-18 09:00:00' WHERE id = 11;
UPDATE article SET prixReference = 650000.00,  sourcePrixReference = 'BC', dateDernierPrix = '2026-11-18 09:00:00' WHERE id = 15;
UPDATE article SET prixReference = 1100000.00, sourcePrixReference = 'BC', dateDernierPrix = '2026-11-26 09:00:00' WHERE id = 16;
UPDATE article SET prixReference = 480000.00,  sourcePrixReference = 'BC', dateDernierPrix = '2026-11-24 09:00:00' WHERE id = 17;
UPDATE article SET prixReference = 250000.00,  sourcePrixReference = 'BC', dateDernierPrix = '2026-11-24 09:00:00' WHERE id = 21;

-- ------------------------------------------------------------
-- Historique des prix par article
-- ------------------------------------------------------------
CREATE TABLE historiquePrixArticle (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idArticle INT NOT NULL,
  prixUnitaire DECIMAL(15,2) NOT NULL CHECK (prixUnitaire >= 0),
  devise VARCHAR(10) NOT NULL DEFAULT 'Ar',
  source VARCHAR(30) NOT NULL,
  typeDocumentSource VARCHAR(50) NULL,
  idDocumentSource INT NULL,
  idFournisseur INT NULL,
  datePrix DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  statut VARCHAR(30) NOT NULL DEFAULT 'PROPOSE',
  idValideur INT NULL,
  dateValidation DATETIME NULL,
  motif VARCHAR(500) NULL,
  CONSTRAINT fk_histprix_article FOREIGN KEY (idArticle) REFERENCES article(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_histprix_fournisseur FOREIGN KEY (idFournisseur) REFERENCES fournisseur(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_histprix_valideur FOREIGN KEY (idValideur) REFERENCES employee(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  INDEX idx_histprix_article_date (idArticle, datePrix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO historiquePrixArticle (id, idArticle, prixUnitaire, source, typeDocumentSource, idDocumentSource, idFournisseur, datePrix, statut, idValideur, dateValidation, motif) VALUES
(1, 10, 4800000.00, 'BC', 'BonDeCommande', 1, 2, '2026-11-18 09:00:00', 'VALIDE', 3, '2026-11-18 09:00:00', 'Prix du bon de commande BC-000001'),
(2, 11, 950000.00,  'BC', 'BonDeCommande', 1, 2, '2026-11-18 09:00:00', 'VALIDE', 3, '2026-11-18 09:00:00', 'Prix du bon de commande BC-000001'),
(3, 15, 650000.00,  'BC', 'BonDeCommande', 1, 2, '2026-11-18 09:00:00', 'VALIDE', 3, '2026-11-18 09:00:00', 'Prix du bon de commande BC-000001'),
(4, 16, 1100000.00, 'BC', 'BonDeCommande', 3, 2, '2026-11-26 09:00:00', 'VALIDE', 3, '2026-11-26 09:00:00', 'Prix du bon de commande BC-000003'),
(5, 17, 480000.00,  'BC', 'BonDeCommande', 2, 4, '2026-11-24 09:00:00', 'VALIDE', 3, '2026-11-24 09:00:00', 'Prix du bon de commande BC-000002'),
(6, 21, 250000.00,  'BC', 'BonDeCommande', 2, 4, '2026-11-24 09:00:00', 'VALIDE', 3, '2026-11-24 09:00:00', 'Prix du bon de commande BC-000002');

-- ------------------------------------------------------------
-- Extension des lignes de demande d'achat
-- ------------------------------------------------------------
ALTER TABLE demandeAchatDetail
  MODIFY COLUMN idArticle INT NULL,
  ADD COLUMN typeLigne VARCHAR(30) NOT NULL DEFAULT 'CATALOGUE',
  ADD COLUMN designation VARCHAR(200) NULL,
  ADD COLUMN description VARCHAR(1000) NULL,
  ADD COLUMN caracteristiques VARCHAR(1000) NULL,
  ADD COLUMN referenceProduit VARCHAR(255) NULL,
  ADD COLUMN lienProduit VARCHAR(500) NULL,
  ADD COLUMN idCategorie INT NULL,
  ADD COLUMN unite VARCHAR(30) NULL,
  ADD COLUMN prixUnitaireEstime DECIMAL(15,2) NULL CHECK (prixUnitaireEstime IS NULL OR prixUnitaireEstime >= 0),
  ADD COLUMN sourcePrix VARCHAR(40) NULL,
  ADD COLUMN prixStatut VARCHAR(40) NULL,
  ADD COLUMN montantLigne DECIMAL(15,2) NULL CHECK (montantLigne IS NULL OR montantLigne >= 0),
  ADD CONSTRAINT fk_dad_categorie FOREIGN KEY (idCategorie) REFERENCES categorieArticle(id)
    ON DELETE SET NULL ON UPDATE CASCADE;

-- Renseigner les snapshots des lignes existantes (DA historiques)
UPDATE demandeAchatDetail d
JOIN article a ON a.id = d.idArticle
SET d.designation = a.val,
    d.description = a.desce,
    d.idCategorie = a.idCategorie,
    d.unite = a.unite
WHERE d.idArticle IS NOT NULL;

-- ------------------------------------------------------------
-- Produits candidats (produits hors catalogue saisis par le demandeur)
-- ------------------------------------------------------------
CREATE TABLE produitCandidat (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchatDetail INT NULL,
  designation VARCHAR(200) NOT NULL,
  designationNormalisee VARCHAR(200) NOT NULL,
  description VARCHAR(1000) NULL,
  caracteristiques VARCHAR(1000) NULL,
  referenceProduit VARCHAR(255) NULL,
  lienProduit VARCHAR(500) NULL,
  idCategorie INT NULL,
  unite VARCHAR(30) NULL,
  quantite INT NOT NULL DEFAULT 1 CHECK (quantite > 0),
  prixEstime DECIMAL(15,2) NULL,
  sourcePrixEstime VARCHAR(40) NULL,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
  idArticleCree INT NULL,
  idValideurAchat INT NULL,
  dateValidation DATETIME NULL,
  motif VARCHAR(500) NULL,
  dateCreation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_candidat_detail UNIQUE (idDemandeAchatDetail),
  CONSTRAINT fk_candidat_detail FOREIGN KEY (idDemandeAchatDetail) REFERENCES demandeAchatDetail(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_candidat_categorie FOREIGN KEY (idCategorie) REFERENCES categorieArticle(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_candidat_article FOREIGN KEY (idArticleCree) REFERENCES article(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_candidat_valideur FOREIGN KEY (idValideurAchat) REFERENCES employee(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  INDEX idx_candidat_designation (designationNormalisee),
  INDEX idx_candidat_statut (statut)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- Journal des validations achat (produits et prix)
-- ------------------------------------------------------------
CREATE TABLE validationAchat (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idDemandeAchat INT NOT NULL,
  idDetail INT NULL,
  idUtilisateur INT NOT NULL,
  action VARCHAR(50) NOT NULL,
  ancienneValeur VARCHAR(255) NULL,
  nouvelleValeur VARCHAR(255) NULL,
  motif VARCHAR(500) NULL,
  date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_valachat_da FOREIGN KEY (idDemandeAchat) REFERENCES demandeAchat(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_valachat_detail FOREIGN KEY (idDetail) REFERENCES demandeAchatDetail(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_valachat_utilisateur FOREIGN KEY (idUtilisateur) REFERENCES employee(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  INDEX idx_valachat_da (idDemandeAchat)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- Nouveaux statuts de DA et paramètres
-- ------------------------------------------------------------
INSERT INTO demandeAchatStatut (id, val, desce) VALUES
(7, 'en_validation_achat', 'En attente de validation des produits et des prix par le service achat'),
(8, 'a_completer', 'Complément d''informations demandé au demandeur'),
(9, 'validee_achat', 'Produits et prix validés par le service achat, en attente de validation hiérarchique');

INSERT INTO parametre (cle, valeur, desce) VALUES
('estimation_prix_active', 'true', 'Activer la proposition automatique de prix sur les demandes d''achat'),
('validation_prix_estime_obligatoire', 'true', 'Une ligne avec un prix estimé ou absent doit être validée par le service achat'),
('seuil_moyenne_categorie', '3', 'Nombre minimum d''articles valorisés dans une catégorie pour proposer une moyenne');
