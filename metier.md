# Métier — SOA Achat & Stock

Ce document présente le métier couvert par l'application **SOA Achat & Stock** (SOA Technologies SARL) : concepts, documents, relations et règles de gestion telles qu'elles sont réellement implémentées dans le code et la base `achat_stock`.

## 1. Objet du système

L'application centralise le processus d'achat et la gestion du stock :

- exprimer un besoin (demande d'achat) ;
- faire valider ce besoin par la hiérarchie puis par la Direction Générale ;
- vérifier si le stock disponible peut couvrir tout ou partie du besoin ;
- consulter plusieurs fournisseurs (proformas) et choisir une offre ;
- émettre un bon de commande, suivre les livraisons et réceptionner avec contrôle qualité ;
- gérer les retours fournisseurs et les avoirs ;
- contrôler les factures par rapprochement à trois pièces, puis les payer ;
- tracer toutes les actions sensibles dans un journal d'audit.

> Il n'existe **pas** de module de vente, de devis client, de comptabilité générale ni de multi-devises dans l'application. La devise utilisée est l'Ariary (Ar). Le **proforma fournisseur** joue le rôle d'offre/devis fournisseur.

## 2. Concepts métier

### 2.1 Organisation et utilisateurs

| Concept | Table | Rôle |
|---|---|---|
| Département | `departement` | Unité organisationnelle (Informatique, RH, Achats, Finance, Direction Générale) |
| Service | `service` | Sous-division d'un département |
| Poste | `poste` | Fonction occupée par un employé dans un service |
| Employé | `employee` | Personne physique (matricule, email, date d'embauche, salaire, poste, statut) |
| Utilisateur | `utilisateur` | Compte de connexion lié à un employé et à un rôle ; mot de passe haché BCrypt |
| Rôle | `role` | `direction`, `achat`, `magasinier`, `finance`, `chef_departement`, `chef_service`, `representant_departement`, `employee` |

Le département d'un employé est déduit par la chaîne : `employee → poste → service → departement`. Un chef de département ou de service est référencé par `idChef` sur `departement` / `service`.

### 2.2 Articles et stock

- **Article** : référence achetée ou stockée (désignation, description).
- **Type de stock** : `disponible` ou `quarantaine`.
- **Stock** : quantité par couple `(article, typeStock)` ; contrainte `nbre >= 0`.
- **Mouvement de stock** (`mvtStock`) : entrée ou sortie d'une quantité pour un article et un type de stock, avec date et motif.
- **Règle fondamentale** : toute variation de stock passe par un mouvement ; le stock final est égal à la somme des entrées moins les sorties. Une sortie qui rendrait le stock négatif est refusée.

### 2.3 Demande d'achat (DA)

- Exprimée par un demandeur pour son propre département.
- Champs : date souhaitée, montant estimé, **centre de coût**, justification, date de création, lignes d'articles (quantité demandée, quantité livrée).
- **Statut courant** : dernier enregistrement de `historiqueStatutDa` (date la plus récente).
- **Priorités** (`priorite`) : prix maximum accepté, délai de livraison maximum accepté (jours), délai de paiement minimum souhaité (jours). Chaque valeur saisie ou modifiée est historisée dans `historiquePriorite`.
- **Approbation** : chaque décision est tracée dans `approvalStep` (niveau, approbateur, décision, date, motif). Les seuils sont configurables dans `seuilApprobation` et le cumul dans `parametre`.

### 2.4 Proforma fournisseur

- Offre d'un fournisseur pour le **reliquat** d'une DA (articles et quantités restant à acheter après vérification du stock).
- Champs : fournisseur, délais de livraison et de paiement, lignes (article, quantité, prix unitaire).
- Statuts : `cree` (offre reçue, non retenue) ou `choisi` (offre retenue).
- La comparaison des offres est possible à partir de **3 proformas minimum**.
- **Score de suggestion** :
  `score = 0,5 × (prix min / prix total) + 0,3 × (délai livraison min / délai livraison) + 0,2 × (délai paiement / délai paiement max)`
- Une offre est dite **hors priorité** si son prix total dépasse le prix max, si son délai de livraison dépasse le délai max, ou si son délai de paiement est inférieur au délai minimum souhaité.

### 2.5 Bon de commande (BC)

- Émis par le service achat après **approbation de la DA** et **choix d'un proforma** (un seul BC par proforma dans l'application).
- Contient le fournisseur, le proforma, la date et les lignes commandées (quantité, prix unitaire).
- Statuts : `en_attente`, `partiellement_recu`, `solde`.

### 2.6 Bon de livraison (BL)

- Document du fournisseur constatant une livraison sur un bon de commande.
- Contient les lignes livrées (article, quantité). La quantité livrée ne peut pas dépasser le **reste à livrer** du BC.
- Un BC peut faire l'objet de plusieurs livraisons partielles.

### 2.7 Bon de réception (BR) et contrôle qualité

- Constat de réception d'un **bon de livraison** (un seul BR par BL).
- Pour chaque ligne : quantité **reçue**, quantité **acceptée**, quantité **refusée** (= reçue − acceptée).
- Seule la quantité **acceptée** entre dans le stock **disponible**.
- La quantité **refusée** (article abîmé, non conforme, surplus) entre dans le stock **quarantaine**.
- Statut de ligne : `recu` ou `retourne` (retourné seulement si toute la ligne est retournée).
- La réception met à jour le statut du BC :
  - `solde` lorsque les quantités acceptées nettes couvrent toutes les quantités commandées ;
  - `partiellement_recu` sinon si au moins une réception existe ;
  - `en_attente` sinon.
- Lorsqu'un BC passe à `solde` et que la DA n'est ni `fini` ni `rejetee`, la DA passe à `fini`.

### 2.8 Bon de retour et avoir fournisseur

- Un **bon de retour** enregistre le retour au fournisseur d'une quantité sur une ligne de réception (motif obligatoire).
- Contrainte : quantité retournée ≤ quantité reçue non encore retournée.
- Sortie de stock tracée : prioritairement depuis la **quarantaine** (quantité refusée non encore retournée), puis depuis le **disponible** si le retour porte sur un article accepté.
- Si la ligne est entièrement retournée, son statut devient `retourne`.
- La quantité retournée redevient **à livrer** sur le BC (le BC est recalculé).
- Un **avoir fournisseur** (`avoirFournisseur`) est généré automatiquement lorsque le retour concerne une réception déjà facturée ; ses montants sont calculés sur le prix unitaire du BC et le taux de TVA.

### 2.9 Facture fournisseur

- Établie à partir d'un **bon de réception** ; un numéro unique est généré automatiquement (`FAC` + 6 chiffres, à partir de `FAC000667`).
- **Quantité facturable** d'une ligne de réception = quantité acceptée nette des retours portant sur des articles acceptés − quantités déjà facturées.
- Chaque ligne conserve le prix unitaire HT, la TVA unitaire et le prix TTC ; l'en-tête conserve les montants HT, TVA, TTC et le taux de TVA appliqué (`tva` : 20 % par défaut).
- **Rapprochement à trois pièces** : comparaison BC (quantité commandée, prix unitaire) / réception acceptée / facture, avec tolérances configurables dans `parametre` (`tolerance_prix_pct` = 2 %, `tolerance_quantite_pct` = 0 % par défaut).
- Hors tolérance, la facture est créée au statut **`bloquee`** avec le motif d'écart.
- La finance peut **autoriser une exception motivée** : la facture passe en `impayee` et devient payable.
- La **validation finance** (`valideeFinance`, date, valideur) est distincte du **règlement** (statut de paiement).
- Statuts : `impayee`, `partiellement_payee`, `payee`, `bloquee`.

### 2.10 Paiement

- Rattaché à une facture validée par la finance et non bloquée.
- Montant strictement positif et ≤ reste à payer ; un paiement partiel est autorisé.
- Types : `espece`, `carte`, `virement`, `cheque`, `mobile_money`.
- Après chaque paiement, la facture devient `payee` si le total payé égale le TTC, sinon `partiellement_payee`.

### 2.11 Journal d'audit

- Table `auditLog` : date/heure, utilisateur/employé/rôle, action, entité, identifiant, référence, libellé, état avant, état après, détails.
- Trace les connexions/déconnexions, échecs de connexion et toutes les actions métier sensibles (création, validation, priorités, proformas, commandes, livraisons, réceptions, retours, factures, paiements).
- Consultable et exportable par les rôles `direction`, `chef_departement`, `achat` et `finance`.

### 2.12 Suivi financier (DG & Finance)

- Tableau de bord dédié `/finance`, accessible uniquement aux rôles `direction` et `finance` (contrôle serveur + lien de menu conditionnel).
- **Calculs automatiques sur les données réelles** :
  - engagements financiers = somme des lignes de bons de commande (`prix × quantite`) sur la période ;
  - achats = total TTC des factures non `bloquee` ; avoirs = total TTC des avoirs fournisseurs ; dépenses nettes = achats − avoirs ;
  - paiements effectués = somme des paiements ; paiements en attente = somme des restes à payer (`TTC − total payé`, borné à 0) des factures non bloquées ;
  - rattachement au département via `facture → bonDeReception → bonDeCommande → demandeAchat.idDepartement`, au fournisseur via `bonDeCommande.idFournisseur`.
- **Budgets prévisionnels** : table `budgetDepartement (idDepartement, annee, montantPrevisionnel)` ; comparaison dépenses nettes / budget par département avec pourcentage de consommation, écart et alertes (`OK`, `À surveiller` ≥ 80 %, `Dépassement` > 100 %).
- **Filtres** : période prédéfinie (jour, mois, trimestre, semestre, année en cours) ou personnalisée / toutes périodes, granularité (jour, mois, trimestre, semestre, année), département, fournisseur, type d'opération (`ENGAGEMENT`, `FACTURE`, `PAIEMENT`, `AVOIR`).
- **Restitution** : KPI, graphique barres budget vs dépenses réelles par département (Chart.js local), tableau de consommation budgétaire, suivi fournisseurs (engagé, facturé, avoirs, payé, restant à payer) et historique détaillé des transactions.

## 3. Documents et relations

| Document | Rôle | Créé par (règle applicative) | Lié à |
|---|---|---|---|
| Demande d'achat (DA) | Exprimer un besoin chiffré et justifié | Utilisateur authentifié avec fiche employé (interface : représentant département, chef département/service, employé, direction) | Employé, département, articles |
| Proforma | Offre fournisseur sur le reliquat d'une DA | Service achat / direction | DA, fournisseur, articles |
| Bon de commande (BC) | Engager l'achat auprès du fournisseur choisi | Service achat / direction | DA approuvée, proforma choisi, fournisseur |
| Bon de livraison (BL) | Constater la livraison fournisseur | Service achat / magasinier / direction | BC |
| Bon de réception (BR) | Constater la réception et la qualité | Magasinier / service achat / direction | BC, BL, articles |
| Bon de retour | Retourner un article refusé ou non conforme | Magasinier / service achat / direction | Ligne de BR |
| Avoir fournisseur | Crédit obtenu du fournisseur sur un retour déjà facturé | Généré automatiquement | Bon de retour |
| Facture | Demander le paiement du fournisseur | Service achat / finance / direction | BR, articles, TVA |
| Paiement | Régler tout ou partie d'une facture | Finance / direction | Facture |

### Chaîne documentaire

```mermaid
flowchart LR
    DA["Demande d'achat<br/>(DA)"] -->|"validation hiérarchique"| VAL["DA validée"]
    VAL -->|"vérification stock"| STK["Stock disponible<br/>(sortie)"]
    VAL -->|"reliquat"| PF["Proformas fournisseurs<br/>(≥ 3)"]
    PF -->|"choix de l'offre"| DA2["DA soumise"]
    DA2 -->|"approbation Direction"| APP["DA approuvée"]
    APP --> BC["Bon de commande<br/>(BC)"]
    BC --> BL["Bon de livraison<br/>(BL)"]
    BL --> BR["Bon de réception<br/>(BR)"]
    BR -->|"accepté"| DISPO["Stock disponible"]
    BR -->|"refusé"| QUAR["Stock quarantaine"]
    QUAR -->|"bon de retour"| RET["Bon de retour"]
    RET -->|"si déjà facturé"| AV["Avoir fournisseur"]
    BR -->|"rapprochement 3 pièces"| FAC["Facture"]
    FAC -->|"validation finance"| PAY["Paiement"]
```

### Modèle de données simplifié

```mermaid
erDiagram
    DEPARTEMENT ||--o{ SERVICE : contient
    SERVICE ||--o{ POSTE : contient
    POSTE ||--o{ EMPLOYEE : occupe
    ROLE ||--o{ UTILISATEUR : attribue
    EMPLOYEE ||--o| UTILISATEUR : possede
    EMPLOYEE ||--o{ DEMANDE_ACHAT : exprime
    DEMANDE_ACHAT ||--|{ DEMANDE_ACHAT_DETAIL : contient
    ARTICLE ||--o{ DEMANDE_ACHAT_DETAIL : concerne
    DEMANDE_ACHAT ||--|| PRIORITE : a
    DEMANDE_ACHAT ||--o{ HISTORIQUE_STATUT_DA : historise
    DEMANDE_ACHAT ||--o{ APPROVAL_STEP : approuve
    DEMANDE_ACHAT ||--o{ PROFORMA : consulte
    FOURNISSEUR ||--o{ PROFORMA : emet
    PROFORMA ||--|{ PROFORMA_DETAIL : contient
    PROFORMA ||--o| BON_DE_COMMANDE : genere
    BON_DE_COMMANDE ||--|{ BON_DE_COMMANDE_DETAIL : contient
    BON_DE_COMMANDE ||--o{ BON_DE_LIVRAISON : livre
    BON_DE_LIVRAISON ||--o| BON_DE_RECEPTION : receptionne
    BON_DE_RECEPTION ||--|{ BON_DE_RECEPTION_DETAIL : contient
    BON_DE_RECEPTION_DETAIL ||--o{ BON_DE_RETOUR : retourne
    BON_DE_RETOUR ||--o| AVOIR_FOURNISSEUR : genere
    BON_DE_RECEPTION ||--o{ FACTURE : facture
    FACTURE ||--|{ FACTURE_DETAIL : contient
    FACTURE ||--o{ PAIEMENT : regle
    ARTICLE ||--o{ STOCK : stocke
    ARTICLE ||--o{ MVT_STOCK : mouvemente
```

## 4. Principales règles de gestion (implémentées)

1. **Authentification** : compte utilisateur lié à un employé ; mot de passe vérifié avec BCrypt ; accès aux pages protégé par session.
2. **DA** :
   - montant > 0, date souhaitée, centre de coût et justification obligatoires, au moins un article, pas de doublon d'article dans une DA ;
   - quantité et quantité livrée ≥ 0, quantité livrée ≤ quantité ;
   - statut initial `creee` si toutes les lignes sont des articles catalogue avec prix de référence validé, sinon `en_validation_achat` (validation achat requise) ; une priorité vide est créée automatiquement.
   - **Auto-approbation Direction Générale** : une DA créée par un utilisateur de rôle `direction` est auto-approuvée — passage direct `validee` (validation hiérarchique ignorée) si toutes les lignes sont prêtes, ou après validation achat (`en_validation_achat` → `validee_achat` → `validee`) sinon ; de même, la soumission de l'offre (`soumise` → `approuvee`) est automatique. Chaque auto-approbation est tracée dans l'historique et le journal d'audit (`AUTO_APPROBATION_DA`).
3. **Validation hiérarchique** : réservée à un chef de département du même département ou à la direction ; la DA doit être `creee` (flux standard) ou `validee_achat` (après validation achat des produits/prix) ; le créateur ne peut pas être l'approbateur.
4. **Approbation finale** : réservée à la direction ; la DA doit être `soumise` ; motif obligatoire en cas de rejet ; respect des niveaux d'approbation requis (cumul paramétrable).
5. **Priorités** : délais > 0, prix > 0 ; la priorité de livraison est modifiable par le demandeur, le service achat ou la direction ; les priorités prix/paiement par la finance ou la direction ; la médiation par la direction seule ; chaque modification est historisée.
6. **Vérification du stock** : sur une DA `validee` par magasinier/achat/direction ; livre au maximum le stock disponible (sortie de stock) et met à jour la quantité livrée ; si tout est livré, la DA passe `fini` ; sinon le reliquat est confié aux proformas.
7. **Proformas** : saisis uniquement sur une DA `validee`, pour tous les articles en reliquat avec la quantité exacte du reliquat et un prix > 0 ; au moins 3 proformas pour suggérer une offre ; un seul proforma `choisi` par DA ; motif obligatoire si l'offre choisie n'est pas la recommandée ; le choix soumet la DA.
8. **BC** : créé uniquement si la DA est `approuvee`, avec le proforma `choisi`, un seul BC par proforma ; statut initial `en_attente`.
9. **BL** : quantité livrée ≤ reste à livrer (quantités commandées − quantités acceptées nettes) ; livraison partielle autorisée ; BC soldé refusé.
10. **BR** : un seul BR par BL ; article présent dans le BC et le BL ; quantité reçue ≤ quantité du BL ; **cumul accepté ≤ quantité commandée** (les quantités refusées en quarantaine ne consomment pas le reliquat accepté : un remplacement pour un article refusé est donc autorisé, même avant son retour) ; acceptée ≤ reçue ; acceptée → disponible, refusée → quarantaine ; mise à jour du statut BC et clôture éventuelle de la DA.
11. **Retour** : quantité > 0 et ≤ reçue non retournée ; motif obligatoire ; sortie de stock tracée ; avoir généré si le BR est déjà facturé ; statut de ligne `retourne` seulement si toute la ligne est retournée.
12. **Facture** :
    - article différent du BC → exception « faire un bon de retour » ;
    - quantité saisie = quantité facturable restante (après déduction des quantités déjà facturées) sinon refus ;
    - écart de prix ou de quantité au-delà des tolérances → facture `bloquee` ;
    - sinon facture `impayee` validée finance ;
    - TVA et prix historisés dans la facture et ses lignes ;
    - exception autorisable uniquement par la finance/direction avec motif.
13. **Paiement** : uniquement sur facture validée non bloquée ; montant > 0 et ≤ reste à payer ; statut facture recalculé automatiquement (`partiellement_payee` ou `payee`).
14. **Audit** : chaque action métier sensible appelle `AuditService.log(...)` avec l'utilisateur, l'action, l'entité, la référence, l'état avant/après et les détails ; consultation restreinte aux rôles autorisés.

### 4.1 Restrictions d'accès et périmètre de consultation

Le contrôle serveur est centralisé dans `AccesService` et appliqué sur **toutes les routes de consultation** (listes, fiches, formulaires, exports), pas uniquement sur les actions d'écriture. Les liens du menu latéral et les boutons d'action sont masqués selon le rôle.

| Rôle | Demandes d'achat visibles | Proformas | BC / BL / BR | Factures | Paiements | Stock | `/finance` | `/audit` |
|---|---|---|---|---|---|---|---|---|
| `employee` | **ses propres DA uniquement** | non | non | non | non | non | non | non |
| `representant_departement`, `chef_service` | DA de **son département** | non | non | non | non | non | non | non |
| `chef_departement` | DA de **son département** (lecture + validation hiérarchique de son département) | non | non | non | non | non | non | oui |
| `magasinier` | toutes (lecture + vérification stock) | non | lecture + saisie BL/BR + retours | non | non | oui | non | non |
| `achat` | toutes | lecture + saisie + choix d'offre | lecture + saisie BC/BL/BR | lecture + saisie | non | oui | non | oui |
| `finance` | toutes (priorités prix/paiement) | non | lecture | lecture + saisie + exceptions | lecture + saisie | oui | oui | oui |
| `direction` | toutes | toutes | toutes | toutes | toutes | oui | oui | oui |

- **Employé simple** : la liste `/da` et le tableau de bord sont filtrés sur ses propres demandes ; l'ouverture d'une fiche d'un autre demandeur est refusée (redirection + message).
- **Chef de département / chef de service / représentant** : périmètre limité aux DA de leur département ; la validation hiérarchique reste réservée au chef de département du département concerné (ou à la direction).
- **Employé, chef de service, chef de département, représentant** : n'accèdent ni aux proformas, ni aux BC/BL/BR, ni aux factures, ni aux paiements, ni à l'état du stock, ni aux exports correspondants.
- **Exports** : `/export/list/{type}` et `/export/document/{type}/{id}` vérifient le rôle et, pour une DA, l'appartenance au périmètre (réponse HTTP 403 sinon) ; l'employé ne peut exporter que ses propres DA en document.
- **Tableau de bord** : les compteurs BC, factures, alertes de stock et les dernières DA affichées sont filtrés selon le rôle et le périmètre de l'utilisateur connecté.
- **Suivi en lecture seule des demandes** : la page `/suivi` et la fiche DA (`/da/{id}`) présentent l'avancement de chaque demande (étape, progression, BC, BL, BR, factures rattachés) au demandeur et aux rôles ayant accès à la DA. Un émetteur peut ouvrir en **lecture seule** les fiches BC, BL, BR et facture liées à sa demande (ou à une demande de son département pour un chef de département / chef de service / représentant) : les boutons d'export, de création et les actions métier restent masqués, et les détails de paiement ne sont pas exposés. Les listes globales BC/BL/BR/factures restent réservées aux rôles aval.

## 5. Paramétrage

| Paramètre | Table | Valeur de test |
|---|---|---|
| Seuils d'approbation | `seuilApprobation` | N1 ≤ 1 000 000 Ar ; N2 ≤ 5 000 000 Ar ; N3 au-delà |
| Cumul des validations | `parametre.approbation_cumulative` | `true` |
| Tolérance écart prix facture / BC | `parametre.tolerance_prix_pct` | `2` (%) |
| Tolérance écart quantité | `parametre.tolerance_quantite_pct` | `0` (%) |
| Taux de TVA | `tva` | `20` (%) |
| Estimation de prix activée | `parametre.estimation_prix_active` | `true` |
| Validation des prix estimés obligatoire | `parametre.validation_prix_estime_obligatoire` | `true` |
| Seuil moyenne de catégorie | `parametre.seuil_moyenne_categorie` | `3` articles valorisés |

Les seuils et paramètres sont stockés en base et lus à l'exécution : ils peuvent être modifiés sans changer le code.


## 6. Évolution : prix automatiques et produits hors catalogue

- **Prix de référence article** (`article.prixReference`, `sourcePrixReference`, `dateDernierPrix`) : dernier prix HT validé, historisé dans `historiquePrixArticle` (source BC, facture, proforma, manuel, validation achat).
- **Proposition de prix sur une DA** : pour chaque ligne, le système propose un prix unitaire et un statut : prix catalogue validé, dernier prix connu, estimation par moyenne de catégorie (à confirmer), ou aucun prix (à valider par le service achat). Le montant total de la DA est calculé automatiquement côté serveur à partir des lignes.
- **Nouveau produit (hors catalogue)** : saisi librement par le demandeur (désignation, description, caractéristiques, référence, lien, catégorie, unité, quantité, prix indicatif facultatif). Il crée un **produit candidat** (`produitCandidat`) sans l'ajouter directement au catalogue. Une recherche de doublons est proposée ; un doublon exact de désignation normalisée est bloqué à la saisie.
- **Validation achat** (`validationAchat`) : le service achat (ou la direction) valide/corrige le prix d'une ligne d'article existant, valide un produit candidat en créant l'article au catalogue (code `ART-xxxxxx`, prix de référence, historique), le fusionne avec un article existant, demande un complément au demandeur ou le rejette avec motif. Chaque décision est historisée dans `validationAchat` et `auditLog`.
- **Statuts supplémentaires de DA** : `en_validation_achat` (produit ou prix à confirmer), `a_completer` (complément demandé au demandeur), `validee_achat` (produits et prix confirmés, en attente de validation hiérarchique). Les DA entièrement composées d'articles catalogue avec prix validé conservent le flux direct `creee → validee`.
- **Catalogue articles** (`/articles`) : consultation des articles, catégories, prix de référence et historique des prix ; modification du prix ou de la fiche réservée au service achat et à la direction.


## 6.1 Référentiel des centres de coût

Le centre de coût d'une DA n'est plus un texte libre : il est choisi dans un référentiel `centreCout` (`id`, `code` unique, `libelle`, `description`, `idDepartement`, `actif`). Chaque DA référence un `idCentreCout` (clé étrangère obligatoire). Les centres inactifs ne sont plus proposés à la saisie. Exemples : `INFO-CAPEX-2026`, `RH-FORMATION-2026`, `INFO-RESEAU-2026`, `DG-FONCTIONNEMENT-2026`, `FIN-EXPLOITATION-2026`, `ACHATS-LOGISTIQUE-2026`.

## 7. Notifications internes

- Table `notification` : destinataire (`idUtilisateur`), type, titre, message, lien vers le document concerné, référence, statut lu/non lu, date de création.
- Les notifications sont créées automatiquement lors des événements métier : DA nécessitant une validation achat, DA prête pour validation hiérarchique, validation/rejet, vérification du stock, reliquat à consulter, DA soumise pour approbation, approbation/rejet final, création de BC/BL/BR, article refusé en quarantaine, bon de retour/avoir, facture bloquée ou à payer, exception finance, paiement.
- Chaque utilisateur consulte ses propres notifications (`/notifications`), avec compteur de non-lues dans la barre supérieure, filtre « toutes / non lues », ouverture vers le document lié et marquage comme lu (individuel ou global).
