# Flux opérationnels — SOA Achat & Stock

Ce document décrit **qui fait quoi**, les statuts et le déroulement réel des processus dans l'application.

## 1. Rôles et responsabilités

| Rôle | Responsabilités dans l'application |
|---|---|
| **Demandeur** (`representant_departement`, également `employee`, `chef_service`, `chef_departement`, `direction` via l'interface) | Crée une demande d'achat pour son propre département (date souhaitée, centre de coût, justification, lignes articles et/ou nouveaux produits) ; consulte les prix proposés et le total estimé ; complète sa DA si le service achat le demande (`a_completer`) ; peut saisir la **priorité de livraison** s'il est le créateur |
| **Chef de département** (`chef_departement`) | Valide ou rejette hiérarchiquement une DA `creee` ou `validee_achat` de son département ; peut consulter le journal d'audit |
| **Chef de service** (`chef_service`) | Peut créer une DA pour son département et consulter les documents ; la validation hiérarchique est assurée par le chef de département ou la direction (étapes tracées dans `approvalStep`) |
| **Magasinier** (`magasinier`) | Vérifie le stock disponible d'une DA `validee` (sortie de stock + quantité livrée) ; saisit les bons de livraison ; saisit les réceptions avec contrôle qualité (accepté / refusé) ; enregistre les bons de retour |
| **Service achat** (`achat`) | Valide les produits candidats et les prix estimés (création/fusion au catalogue, complément, rejet) ; gère le catalogue et les prix de référence ; saisit les proformas fournisseurs ; compare les offres et envoie le choix de l'offre ; crée les bons de commande ; peut saisir BL, BR, factures ; consulte le journal d'audit |
| **Finance** (`finance`) | Saisit les priorités **prix et paiement** ; contrôle/valide les factures (rapprochement à trois pièces), autorise les exceptions motivées ; enregistre les paiements ; consulte le journal d'audit et le **tableau de bord financier** (`/finance`) |
| **Direction Générale** (`direction`) | Médie les priorités ; approuve ou rejette la DA `soumise` (décision finale) ; peut effectuer les actions des autres rôles ; consulte le journal d'audit et le **tableau de bord financier** (`/finance`) |
| **Employé** (`employee`) | Crée des DA pour son département et ne consulte que **ses propres DA** ; aucun accès aux proformas, BC, BL, BR, factures, paiements, stock, `/finance` ni `/audit` |

> **Contrôle serveur** : le créateur d'une DA ne peut jamais être son approbateur (`ApprobationService`), sauf règle explicite d'**auto-approbation** pour une DA créée par la Direction Générale (validations hiérarchique et finale automatiques, tracées). Les actions sensibles et **toutes les consultations** (listes, fiches, formulaires, exports) vérifient le rôle et le périmètre de l'utilisateur connecté via `AccesService` : un employé ne voit que ses DA, un chef de département / chef de service / représentant ne voit que les DA de son département, et les documents aval (proformas, BC, BL, BR, factures, paiements, stock) ne sont accessibles qu'aux rôles concernés (voir §10).

## 2. Statuts des documents

| Document | Statuts | Signification |
|---|---|---|
| Demande d'achat (flux standard) | `creee` → `validee` → `soumise` → `approuvee` → `fini` | `creee` : exprimée (articles catalogue avec prix validé) ; `validee` : validée hiérarchiquement ; `soumise` : offre choisie, en attente de décision finale ; `approuvee` : autorisée par la Direction ; `fini` : entièrement satisfaite (stock et/ou achat). Les DA avec produit hors catalogue ou prix à confirmer passent d'abord par `en_validation_achat` puis `validee_achat` (voir §7) avant la validation hiérarchique. |
| Demande d'achat (rejet) | `rejetee` | Rejetée par la hiérarchie, la Direction ou le service achat (toutes lignes rejetées) |
| Demande d'achat (évolution prix/produits) | `en_validation_achat` → `validee_achat` (ou `a_completer` → `en_validation_achat`) | Validation achat requise si la DA contient un nouveau produit ou un prix estimé/absent ; `a_completer` : informations demandées au demandeur ; `validee_achat` : produits et prix confirmés, en attente de validation hiérarchique |
| Produit candidat | `EN_ATTENTE` → `VALIDE` / `FUSIONNE` / `REJETE` ; `A_COMPLETER` | Produit hors catalogue en attente de qualification achat |
| Proforma | `cree` → `choisi` | `cree` : reçu/non retenu ; `choisi` : retenu pour le BC |
| Bon de commande | `en_attente` → `partiellement_recu` → `solde` | Recalculé à partir des quantités acceptées nettes des réceptions et retours |
| Ligne de réception | `recu` → `retourne` | `retourne` seulement si la totalité de la ligne est retournée |
| Facture | `impayee` → `partiellement_payee` → `payee` ; `bloquee` | `bloquee` : écart hors tolérance au rapprochement à trois pièces ; après exception finance elle repasse `impayee` |
| Validation finance (facture) | `valideeFinance` = oui/non | Distincte du règlement : une facture peut être validée mais impayée |

## 3. Flux global achats & stock

```mermaid
flowchart TD
    A["Connexion utilisateur"] --> B["Création DA<br/>statut creee"]
    B --> C{"Validation hiérarchique<br/>(chef département / direction)"}
    C -->|Rejet| R1["DA rejetee"]
    C -->|Validation| D["DA validee"]
    D --> E["Vérification du stock<br/>(magasinier / achat / direction)"]
    E -->|"Stock suffisant : tout livré"| F["DA fini"]
    E -->|"Stock partiel / nul : reliquat"| G["Priorités<br/>livraison, prix, paiement<br/>médiation éventuelle"]
    G --> H["Saisie des proformas fournisseurs<br/>(≥ 3)"]
    H --> I["Suggestion de la meilleure offre<br/>score + KPI vs priorités"]
    I --> J["Choix de l'offre<br/>statut DA soumise"]
    J --> K{"Approbation Direction Générale"}
    K -->|Rejet motivé| R2["DA rejetee"]
    K -->|Approbation| L["DA approuvee"]
    L --> M["Création du bon de commande<br/>BC en_attente"]
    M --> N["Bon de livraison fournisseur<br/>(total ou partiel)"]
    N --> O["Bon de réception + contrôle qualité"]
    O -->|"Accepté"| P["Entrée en stock disponible"]
    O -->|"Refusé"| Q["Entrée en quarantaine"]
    Q -->|"Bon de retour"| S["Sortie de stock tracée<br/>+ avoir si déjà facturé"]
    P --> T["Mise à jour statut BC"]
    S --> T
    T -->|"Toutes quantités acceptées nettes reçues"| U["BC solde → DA fini"]
    T -->|"Partiel"| N
    O --> V["Facture : rapprochement 3 pièces"]
    V -->|"Écart hors tolérance"| W["Facture bloquee"]
    W -->|"Exception motivée finance"| X["Facture impayee validée"]
    V -->|"Conforme"| X
    X --> Y["Paiement partiel ou total"]
    Y --> Z["Facture partiellement_payee / payee"]
```

## 4. Diagramme de séquence — scénario nominal (DA-000001)

```mermaid
sequenceDiagram
    actor D as Demandeur (Tiana - Informatique)
    actor C as Chef département (Solofo)
    actor M as Magasinier (Jean)
    actor F as Finance (Lala)
    actor A as Service achat (Toky)
    actor G as Direction (Hery)

    D->>Systeme: Crée DA-000001 (30 000 000 Ar, 10 PC, 10 écrans, 10 SSD)
    Systeme-->>D: DA creee + priorité vide
    C->>Systeme: Validation hiérarchique (N1/N2)
    Systeme-->>D: DA validee (étapes N1/N2 tracées)
    M->>Systeme: Vérification du stock
    Systeme-->>M: 6 PC + 8 écrans + 4 SSD livrés du stock ; reliquats 4 PC, 2 écrans, 6 SSD
    D->>Systeme: Priorité livraison 15 jours
    F->>Systeme: Priorité prix max 28 000 000 Ar / paiement 30 jours
    A->>Systeme: Saisie 4 proformas (Bureau Plus, TechnoStore, Digital Import, Sodimad)
    Systeme-->>A: Scores + offre recommandée TechnoStore (0,9284)
    A->>Systeme: Choix TechnoStore (PF-000002)
    Systeme-->>G: DA soumise
    G->>Systeme: Approbation finale (N3)
    Systeme-->>A: DA approuvee
    A->>Systeme: Création BC-000001 (25 000 000 Ar)
    M->>Systeme: BL-000001 partiel (2 PC, 2 écrans, 4 SSD)
    M->>Systeme: BR-000001 : 3 SSD acceptés, 1 SSD refusé en quarantaine
    M->>Systeme: Bon de retour 1 SSD (sortie quarantaine)
    M->>Systeme: BL-000002 (2 PC, 3 SSD) puis BR-000002
    Systeme-->>A: BC-000001 solde → DA-000001 fini
    F->>Systeme: Facture FAC000667 (BR1) et FAC000668 (BR2)
    F->>Systeme: Paiements partiels puis solde de FAC000667
    Systeme-->>G: Journal d'audit complet (qui, quand, quoi, état)
```

## 5. Scénario métier complet (données de test)

1. **Expression du besoin** — Tiana (représentant département Informatique) crée `DA-000001` : montant estimé 30 000 000 Ar, centre de coût `INFO-CAPEX-2026`, date souhaitée 10/12/2026, justification « Renouvellement du parc informatique… », lignes : 10 PC Dell Latitude 5540, 10 écrans 24", 10 SSD 1 To. Statut `creee`.
2. **Validation hiérarchique** — Le chef de département Informatique valide la demande (étapes N1 et N2 tracées dans `approvalStep`) : statut `validee`. (Une DA peut aussi être rejetée avec motif.)
3. **Vérification du stock** — Jean (magasinier) vérifie le stock : 6 PC, 8 écrans et 4 SSD sont livrés depuis le stock disponible (mouvements de sortie). Reliquats : 4 PC, 2 écrans, 6 SSD. La DA reste `validee` et le reliquat part en consultation fournisseur.
4. **Priorités** — Tiana saisit un délai de livraison max de 15 jours ; Lala (finance) confirme un prix max de 28 000 000 Ar et un délai de paiement min de 30 jours. Tout est historisé dans `historiquePriorite`.
5. **Consultation fournisseurs** — Toky (achat) saisit 4 proformas (Bureau Plus, TechnoStore, Digital Import, Sodimad). Le score désigne TechnoStore (25 000 000 Ar, 10 j livraison, 45 j paiement) comme offre recommandée (score 0,9284), dans les priorités ; Digital Import est moins cher mais hors priorité (livraison 20 j > 15 j).
6. **Choix de l'offre** — Toky choisit TechnoStore. La DA passe `soumise` avec le motif du choix. (Choisir une autre offre que la recommandée exige un motif.)
7. **Approbation finale** — Hery (Direction Générale) approuve : statut `approuvee`, étape N3 enregistrée.
8. **Commande** — Toky crée `BC-000001` chez TechnoStore pour le reliquat : 4 PC × 4 800 000 Ar, 2 écrans × 950 000 Ar, 6 SSD × 650 000 Ar = 25 000 000 Ar. Statut `en_attente`.
9. **Livraison et réception qualité** —
   - `BL-000001` (25/11) : 2 PC, 2 écrans, 4 SSD. `BR-000001` : 2 PC acceptés, 2 écrans acceptés, 4 SSD reçus dont **3 acceptés** (stock disponible) et **1 refusé** (quarantaine). BC `partiellement_recu`.
   - Bon de retour du SSD endommagé (27/11) : sortie de quarantaine tracée ; la quantité redevient à livrer. Aucun avoir n'est généré car la réception n'est pas encore facturée.
   - `BL-000002` (28/11) : 2 PC, 3 SSD. `BR-000002` : tout accepté. Les quantités acceptées nettes couvrent le BC : `BC-000001` devient `solde` et `DA-000001` passe `fini`.
10. **Facturation** — La finance établit `FAC000667` sur BR1 (quantité SSD facturable = 3 ; HT 13 450 000 Ar, TVA 20 % 2 690 000 Ar, TTC 16 140 000 Ar) et `FAC000668` sur BR2 (TTC 13 860 000 Ar). Le rapprochement à trois pièces est conforme, les factures sont validées finance et `impayee`.
11. **Paiement** — `FAC000667` est réglée en deux fois (virement 10 000 000 Ar puis chèque 6 140 000 Ar) → `payee`. `FAC000668` reçoit un paiement mobile partiel de 5 000 000 Ar → `partiellement_payee` (reste 8 860 000 Ar).
12. **Audit** — Toutes les actions ci-dessus sont consultables dans **Journal d'audit** (`/audit`) et exportables en PDF/CSV/Excel.

### Variantes gérées par l'application

- **DA entièrement couverte par le stock** (ex. `DA-000007`) : la vérification du stock livre tout et passe directement la DA à `fini`, sans proforma ni BC.
- **Facture bloquée** : si le prix facturé s'écarte du prix du BC au-delà de la tolérance (ex. 1 100 000 Ar au lieu de 1 000 000 Ar, écart 10 % > 2 %), la facture est créée `bloquee` avec le motif. La finance peut alors saisir une **exception motivée** : la facture devient `impayee` et payable.
- **Retour sur réception déjà facturée** : le bon de retour génère un **avoir fournisseur** (numéro `AVxxxxxx`) et une sortie de stock tracée.

## 6. Journal d'audit — accessible où ?

- Menu **Journal d'audit** (`/audit`) pour les rôles `direction`, `chef_departement`, `achat`, `finance`.
- Filtres disponibles : recherche libre, action, entité, utilisateur, période (date début / date fin), pagination.
- Export PDF / CSV / XLSX / XLS respectant les filtres appliqués.
- Raccourci depuis la fiche d'une DA : bouton **Audit** (pour les rôles autorisés).


## 7. Flux ajouté : prix automatiques et produits hors catalogue

```mermaid
flowchart TD
    A["Demandeur crée une DA<br/>ligne catalogue ou nouveau produit"] --> B["Proposition automatique de prix<br/>(catalogue, dernier prix, moyenne catégorie ou à valider)<br/>+ total calculé"]
    B --> C{"Toutes les lignes catalogue<br/>avec prix validé ?"}
    C -->|Oui| D["DA creee → validation hiérarchique<br/>(flux existant inchangé)"]
    C -->|Non| E["DA en_validation_achat"]
    E --> F["Service achat : validation des prix<br/>et des produits candidats"]
    F -->|Complément demandé| G["DA a_completer<br/>→ demandeur complète → en_validation_achat"]
    F -->|Produit validé / fusionné<br/>et prix confirmé| H["Article au catalogue créé ou lié<br/>DA validee_achat"]
    F -->|Toutes les lignes rejetées| R["DA rejetee"]
    H --> D
    D -->|Suite du flux| I["validee → soumise → approuvee → fini<br/>(stock, proformas, BC, réception, facture, paiement)"]
```

### Scénario : article catalogue sans prix
1. Demandeur sélectionne un article sans prix de référence → le système affiche « Prix à valider ».
2. La DA est créée en `en_validation_achat` (total partiel).
3. Le service achat saisit et valide le prix (la ligne passe `VALIDE_ACHAT` ; si l'article n'avait pas de prix de référence, il est mis à jour dans le catalogue et historisé).
4. Quand toutes les lignes sont prêtes, la DA passe automatiquement `validee_achat`, puis suit la validation hiérarchique normale.

> **Auto-approbation Direction Générale** : si le créateur de la DA a le rôle `direction`, la validation hiérarchique et l'approbation finale sont automatiques. La DA créée par la Direction passe directement `validee` (ou `validee_achat` → `validee` après validation achat), et le choix d'offre la fait passer directement `approuvee` (notification `DA_APPROUVEE` au service achat et au créateur). Traces : historique de statut, audit `AUTO_APPROBATION_DA`, notification `STOCK_A_VERIFIER` au magasinier.

### Scénario : nouveau produit
1. Demandeur saisit un produit libre (désignation, description, caractéristiques, référence/lien, catégorie, unité, quantité, prix indicatif facultatif) ; un doublon exact de désignation normalisée est refusé.
2. Un `produitCandidat` est créé (`EN_ATTENTE`) et la DA passe `en_validation_achat`.
3. Le service achat consulte les suggestions de doublons, puis :
   - **valide** : création de l'article au catalogue (code `ART-xxxxxx`, prix de référence, historique), liaison à la ligne, `validee_achat` ;
   - **fusionne** avec un article existant : aucun nouvel article créé ;
   - **demande un complément** : `a_completer`, le demandeur complète puis resoumet (`en_validation_achat`) ;
   - **rejette** avec motif : la ligne est retirée ; si plus aucune ligne → DA `rejetee`, sinon le total est recalculé et la DA continue.
4. Le catalogue est consultable et modifiable (prix, fiche article) sur `/articles` par le service achat / la direction ; chaque changement de prix est historisé et audité.


## 8. Notifications par rôle

| Événement | Destinataires | Lien |
|---|---|---|
| DA créée avec produit hors catalogue ou prix à confirmer | Service achat | `/da/{id}/validation-achat` |
| DA créée avec prix catalogue valides | Chef de département du demandeur | `/da/{id}/validation` |
| Complément demandé par l'achat | Demandeur (créateur) | `/da/{id}/completer` |
| Complément fourni par le demandeur | Service achat | `/da/{id}/validation-achat` |
| Validation achat terminée | Demandeur + chef de département | `/da/{id}` / `/da/{id}/validation` |
| DA validée hiérarchiquement | Demandeur + magasinier | `/da/{id}` |
| Reliquat après vérification du stock | Service achat | `/da/{id}` |
| Offre choisie et DA soumise | Direction + demandeur | `/da/{id}/approbation` |
| DA approuvée | Demandeur + service achat | `/bc/form?daId={id}` |
| Bon de commande créé | Magasinier + demandeur | `/bc/{id}` |
| Bon de livraison créé | Magasinier | `/br/form?blId={id}` |
| Réception / article refusé en quarantaine | Demandeur, achat, magasinier | `/br/{id}` |
| BC soldé / DA clôturée | Demandeur | `/da/{id}` |
| Bon de retour / avoir fournisseur | Achat + finance | `/br/{id}` |
| Facture bloquée ou à payer, paiement | Finance (+ achat selon cas) | `/facture/{id}` |


## 9. Tableau de bord financier DG & Finance

- Menu **Suivi financier** (`/finance`) visible uniquement pour les rôles `direction` et `finance` ; toute autre tentative de rôle est refusée avec redirection et message.
- Indicateurs : engagements (BC), achats facturés, dépenses nettes (achats − avoirs), paiements effectués, paiements en attente.
- Analyse par période (jour / mois / trimestre / semestre / année, ou personnalisée / toutes périodes) avec granularité configurable et filtres département, fournisseur et type d'opération.
- Graphique interactif unique et simple (barres budget prévisionnel vs dépenses réelles par département) + tableaux département (budget, écart, % de consommation, alerte), fournisseur (engagé, facturé, payé, restant à payer) et historique détaillé des transactions repliable.
- Budgets prévisionnels stockés dans `budgetDepartement` (seed 2026 pour les 5 départements).


## 10. Restrictions d'accès réalistes (consultation et exports)

| Rôle | DA | Proformas | BC / BL / BR | Factures | Paiements | Stock | `/finance` | `/audit` |
|---|---|---|---|---|---|---|---|---|
| `employee` | ses propres DA | — | — | — | — | — | — | — |
| `representant_departement`, `chef_service` | son département | — | — | — | — | — | — | — |
| `chef_departement` | son département (+ validation hiérarchique) | — | — | — | — | — | — | oui |
| `magasinier` | toutes (vérification stock) | — | lecture + saisie BL/BR/retours | — | — | oui | — | — |
| `achat` | toutes | lecture/saisie/choix | lecture + saisie | lecture + saisie | — | oui | — | oui |
| `finance` | toutes | — | lecture | lecture + saisie + exceptions | lecture + saisie | oui | oui | oui |
| `direction` | toutes | toutes | toutes | toutes | toutes | oui | oui | oui |

- Toute tentative d'accès hors périmètre est refusée côté serveur (redirection avec message d'erreur) ; les exports hors rôle ou hors périmètre renvoient HTTP 403.
- Le menu latéral n'affiche que les rubriques autorisées (`canProforma`, `canBc`, `canBl`, `canBr`, `canFacture`, `canPaiement`, `canStock`, `canAudit`) et les boutons d'action des fiches sont filtrés par rôle.
- Le tableau de bord est filtré : un employé ne voit que ses DA (aucun compteur BC/facture/stock) ; un chef ne voit que son département ; un magasinier ou un acheteur voit les DA/BC/BL/BR/stock selon son rôle ; la finance et la direction voient l'ensemble.
- Une DA affichée à un rôle sans droit proforma masque le bloc « Proformas fournisseurs » ; une facture consultée par le service achat masque le bloc paiements.
- **Suivi en lecture seule** : la page `/suivi` (« Suivi des demandes » dans le menu) et la fiche DA montrent l'évolution de chaque demande (étape, progression, BC, BL, BR, factures liés). L'émetteur (créateur ou périmètre départemental) peut ouvrir les fiches BC/BL/BR/facture liées en lecture seule (sans export ni actions), avec les paiements masqués sur la facture ; les listes globales restent interdites.
