# achat-stock-MrTovo

Système d'information de gestion des achats et du stock (Spring Boot + Thymeleaf + MariaDB).

## 1. Base de données

- Base : `achat_stock` (MariaDB / MySQL, InnoDB, utf8mb4)
- Utilisateur applicatif : `achat_user` / `achat2026` (droits sur `achat_stock.*`)
- Scripts SQL dans `sql/` :

| Ordre | Fichier | Contenu |
|---|---|---|
| 1 | `00_init.sql` | Recréation de la base `achat_stock` + utilisateur `achat_user` |
| 2 | `base-2026-12-16-authentification.sql` | departement, service, poste, employee, role, utilisateur + données |
| 3 | `base-2026-12-16-da.sql` | article, stock, mouvements, demande d'achat, statuts, priorité + données |
| 4 | `base-2026-12-16-da-proforma.sql` | fournisseur, proforma, proformaDetail + données |
| 5 | `base-2026-12-16-da-priorite.sql` | historiquePriorite + données |
| 6 | `base-2026-12-16-workflow.sql` | seuilApprobation, approvalStep, parametre (tolérances, cumul) + données |
| 7 | `base-2026-12-16-bc.sql` | bonDeCommande, bonDeCommandeDetail + données |
| 8 | `base-2026-12-16-bl.sql` | bonDeLivraison, bonDeLivraisonDetail + données |
| 9 | `base-2026-12-16-br.sql` | bonDeReception, bonDeReceptionDetail (reçu/accepté/refusé), receptionStatut + données |
| 10 | `base-2026-12-16-br-retour.sql` | bonDeRetour, avoirFournisseur + données |
| 11 | `base-2026-12-16-facture.sql` | tva, facture (validation finance, exception), factureDetail, factureStatut + données |
| 12 | `base-2026-12-16-paiement.sql` | typePaiement, paiement + données |
| 13 | `base-2026-12-16-audit.sql` | auditLog (journal d'audit) + données |
| 14 | `base-2026-12-17-evolution-achat.sql` | categorieArticle, historiquePrixArticle, produitCandidat, validationAchat, extension article et demandeAchatDetail, nouveaux statuts DA + données |
| 15 | `base-2026-12-17-notifications.sql` | notification + données de démonstration |

### Initialisation complète (recrée la base)

```bash
# Si MariaDB n'est pas déjà lancé (environnement sans service système) :
bash sql/start_mariadb.sh

# Puis initialiser la base (par défaut root sans mot de passe sur 127.0.0.1:3306) :
bash sql/init_db.sh
# ou : bash sql/init_db.sh <host> <port> <user>
```

> `00_init.sql` supprime et recrée la base `achat_stock` : à n'utiliser que pour réinitialiser les données.

## 2. Données de test

Société fictive : **SOA Technologies SARL** (Antananarivo).

- 5 départements, 10 services, 15 postes, 15 employés, 11 comptes utilisateurs
- 21 articles, stock disponible + quarantaine, 31 mouvements de stock
- 8 demandes d'achat couvrant les statuts du flux de base : `creee` (DA5), `validee` (DA4), `soumise` (DA3), `approuvee` (DA2), `rejetee` (DA6), `fini` (DA1, DA7, DA8). Les statuts `en_validation_achat`, `a_completer` et `validee_achat` sont disponibles pour les nouvelles DA avec prix à confirmer ou produit hors catalogue.
- 13 proformas (3 à 4 offres par DA concernée), 15 historiques de priorité (dont une médiation direction sur DA3)
- 3 bons de commande : BC1 soldé, BC2 soldé, BC3 en attente
- 3 bons de livraison, 3 bons de réception, 1 bon de retour (SSD endommagé)
- 3 factures : payée (FAC000667), partiellement payée (FAC000668), impayée (FAC000669)
- 3 paiements (virement, chèque, mobile money)

### Comptes de test

Mot de passe unique : **`Pass@1234`** (haché BCrypt dans `utilisateur.mdp`).

| Email | Rôle | Employé |
|---|---|---|
| `hery.andrianarivo@soatech.mg` | direction | Hery Andrianarivo (DG) |
| `toky.randriamampionona@soatech.mg` | achat | Toky Randriamampionona |
| `jean.rabehasy@soatech.mg` | magasinier | Jean Rabehasy |
| `lala.ravelomanana@soatech.mg` | finance | Lala Ravelomanana |
| `solofo.rakotoarisoa@soatech.mg` | chef_departement | Solofo Rakotoarisoa (Informatique) |
| `voahangy.ratsimbazafy@soatech.mg` | chef_departement | Voahangy Ratsimbazafy (RH) |
| `manda.rakotondrabe@soatech.mg` | chef_service | Manda Rakotondrabe |
| `tiana.andriatsiferana@soatech.mg` | representant_departement | Tiana Andriatsiferana (Informatique) |
| `lanto.rasoamanana@soatech.mg` | representant_departement | Lanto Rasoamanana (RH) |
| `fara.rasoanaivo@soatech.mg` | employee | Fara Rasoanaivo |
| `haja.rasolofoniaina@soatech.mg` | finance | Haja Rasolofoniaina (Trésorier) |

## 3. Conventions de gestion retenues

- **Stock** : `stock(idArticle, idTypeStock)` est unique ; `nbre >= 0`. Chaque mouvement `mvtStock` porte sur un `idTypeStock` (`disponible` ou `quarantaine`) ; le stock final est toujours égal à la somme des entrées moins les sorties.
- **DA** : le statut courant est le dernier enregistrement de `historiqueStatutDa` (par date). `quantiteLivree <= quantite`.
- **Proforma** : le choix se fait parmi au moins 3 proformas ; un seul proforma `choisi` par DA.
- **Priorités** : `prix` = prix total maximum accepté (Ariary), `delaiPaiement` = délai de paiement minimum souhaité (jours), `delaiLivraison` = délai de livraison maximum accepté (jours). Toute modification est tracée dans `historiquePriorite` (`valeur` en varchar).
- **Score des offres** : `score = 0,5 × (prixMin / prix) + 0,3 × (delaiMin / delaiLivraison) + 0,2 × (delaiPaiement / delaiPaiementMax)` (offres triées par score décroissant).
- **Réception / retour** : un article endommagé ou non conforme entre en quarantaine puis fait l'objet d'un `bonDeRetour` (sortie de quarantaine) ; la quantité retournée redevient à livrer sur le BC. Une ligne de réception passe au statut `retourne` uniquement si elle est entièrement retournée.
- **Facture** : `factureDetail.prixHT` = prix unitaire HT, `prixTVA` = TVA unitaire, `prixTTC` = prix unitaire TTC ; les montants d'en-tête sont les sommes sur les lignes. Quantité facturable = quantité reçue - quantité retournée.
- **Paiement** : statut facture `payee` si total payé = TTC, `partiellement_payee` si 0 < total < TTC, `impayee` si aucun paiement. La validation finance (`valideeFinance`) est distincte du règlement (statut de paiement).

## 4. Application développée (Spring Boot + Thymeleaf)

- **Authentification** : `LoginController` + BCrypt (`spring-security-crypto`), session HTTP, interception des routes (redirection vers `/login`) et contrôle des rôles côté serveur.
- **Workflow d'approbation configurable** : seuils N1/N2/N3 dans `seuilApprobation`, cumul piloté par `parametre.approbation_cumulative`, étapes tracées dans `approvalStep` ; contrôle serveur « créateur ≠ approbateur ». Exemple : une DA de 30 000 000 Ar exige N1, N2 et N3 ; 3 200 000 Ar exige N1 et N2 ; 750 000 Ar exige N1.
- **Demande d'achat** : saisie avec centre de coût et lignes d'articles, liste avec recherche/filtre/pagination, fiche complète, validation hiérarchique, vérification du stock disponible par le magasinier (sortie de stock + quantité livrée, reliquat vers proformas, statut `fini` si tout est livré).
- **Priorités** : livraison, prix/paiement (finance) et médiation Direction ; chaque changement est historisé dans `historiquePriorite`.
- **Proformas** : saisie préremplie depuis les reliquats de la DA, liste avec recherche/filtre/pagination, fiche, suggestion de la meilleure offre selon le score pondéré (au moins 3 proformas obligatoires), proposition avec KPI d'écarts par rapport aux priorités, offre recommandée présélectionnée et motif obligatoire si une autre offre est choisie.
- **Réception et contrôle qualité** : distinction reçu / accepté / refusé ; seule la quantité acceptée entre en stock `disponible`, la quantité refusée entre en `quarantaine` ; bon de retour avec sortie de stock tracée et avoir fournisseur généré si la réception a déjà été facturée ; clôture du BC lorsque les quantités acceptées couvrent la commande.
- **Rapprochement à trois pièces (3-way match)** : comparaison BC / réception acceptée / facture ligne par ligne ; tolérances `tolerance_prix_pct` et `tolerance_quantite_pct` dans `parametre` ; facture `bloquee` hors tolérance ; résolution par exception motivée de la finance ; suivi des quantités déjà facturées pour éviter les doublons.
- **Facture et paiement** : calcul HT / TVA (taux historisé) / TTC, paiements partiels et affectation par facture, statuts `payee`, `partiellement_payee`, `impayee`, `bloquee`.
- **Stock** : page état du stock et journal complet des mouvements avec recherche (article, motif, type, date), filtres (type de stock, type de mouvement, période) et exports filtrés.
- **Notifications internes** : cloche dans la barre supérieure avec compteur de non-lues ; page `/notifications` (toutes / non lues, ouvrir, marquer comme lu, tout marquer comme lu) ; notifications générées automatiquement sur les événements clés (validation achat requise, DA à valider, validée/rejetée, stock à vérifier, reliquat à consulter, approbation attendue, BC/BL/BR, quarantaine, bon de retour/avoir, facture bloquée/à payer, paiement).
- **Exports** : export PDF / CSV / Excel (.xlsx et .xls) des listes filtrées (DA, proformas, BC, BL, BR, factures, paiements, stock, mouvements, journal d'audit) via `/export/list/{type}?format=...&filtres` et des documents métier (DA, proforma, BC, BL, BR, facture, paiement) via `/export/document/{type}/{id}?format=...`. Les PDF incluent l'identité SOA Technologies, les métadonnées du document, les tableaux, totaux et la pagination. Les exports d'audit sont réservés aux rôles autorisés.
- **Journal d'audit / historique global** (`/audit`) : traçabilité « qui ? quand ? quoi ? état avant/après ? » avec filtres (action, entité, utilisateur, période) et exports filtrés. Consultable par `direction`, `chef_departement`, `achat` et `finance`.
- **UI/UX** : design moderne responsive, navigation avec état actif et menu mobile, tableau de bord enrichi (pipeline DA, KPI, alertes, dernières activités), fiches documents, badges de statut, alertes fermables, états de chargement, menus d'export.
- **Proposition automatique de prix & produits hors catalogue** :
  - moteur `PrixEstimationService` : prix catalogue → dernier prix connu (BC/facture/proforma) → moyenne de catégorie → « prix à valider » ;
  - formulaire DA avec lignes catalogue / nouveau produit (désignation, description, caractéristiques, référence, lien, catégorie, unité, prix indicatif), aperçu du prix proposé et total calculé automatiquement ;
  - nouveaux statuts DA : `en_validation_achat`, `a_completer`, `validee_achat` ; validation achat des prix et produits candidats (validation/création d'article, fusion anti-doublon, demande de complément, rejet) ; historique `validationAchat` + audit ;
  - catalogue articles `/articles` : recherche/filtres, prix de référence, historique des prix, modification du prix ou de la fiche article (service achat / direction).

### Documentation métier

- `metier.md` : concepts, documents, relations et règles de gestion.
- `flux.md` : rôles, statuts, flux (diagrammes Mermaid) et scénario métier complet.
- `rapport.md` : rapport récapitulatif des améliorations et des tests.

### Tests

```bash
mvn test
```

Tests fonctionnels : seuils d'approbation, stock négatif interdit, audit et contrôle créateur ≠ approbateur, exports PDF/CSV/XLSX/XLS des listes et documents.

### Lancer l'application

```bash
# S'assurer que MariaDB tourne et que la base est initialisée
bash sql/start_mariadb.sh
bash sql/init_db.sh

# Lancer Spring Boot (port 8080)
mvn spring-boot:run
```

Puis ouvrir `http://localhost:8080/login` et se connecter avec un compte de test (mot de passe `Pass@1234`).
