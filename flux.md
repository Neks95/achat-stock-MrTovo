# Flux opérationnels — SOA Achat & Stock

Ce document décrit **qui fait quoi**, les statuts et le déroulement réel des processus dans l'application.

## 1. Rôles et responsabilités

| Rôle | Responsabilités dans l'application |
|---|---|
| **Demandeur** (`representant_departement`, également `employee`, `chef_service`, `chef_departement`, `direction` via l'interface) | Crée une demande d'achat pour son propre département (date souhaitée, centre de coût, montant, justification, lignes d'articles) ; consulte ses demandes ; peut saisir la **priorité de livraison** (délai maximum) s'il est le créateur |
| **Chef de département** (`chef_departement`) | Valide ou rejette hiérarchiquement une DA `creee` de son département ; peut consulter le journal d'audit |
| **Chef de service** (`chef_service`) | Peut créer une DA pour son département et consulter les documents ; la validation hiérarchique est assurée par le chef de département ou la direction (étapes tracées dans `approvalStep`) |
| **Magasinier** (`magasinier`) | Vérifie le stock disponible d'une DA `validee` (sortie de stock + quantité livrée) ; saisit les bons de livraison ; saisit les réceptions avec contrôle qualité (accepté / refusé) ; enregistre les bons de retour |
| **Service achat** (`achat`) | Saisit les proformas fournisseurs ; compare les offres et envoie le choix de l'offre ; crée les bons de commande ; peut saisir BL, BR, factures ; consulte le journal d'audit |
| **Finance** (`finance`) | Saisit les priorités **prix et paiement** ; contrôle/valide les factures (rapprochement à trois pièces), autorise les exceptions motivées ; enregistre les paiements ; consulte le journal d'audit |
| **Direction Générale** (`direction`) | Médie les priorités ; approuve ou rejette la DA `soumise` (décision finale) ; peut effectuer les actions des autres rôles ; consulte le journal d'audit |
| **Employé** (`employee`) | Consultation et création de DA pour son département |

> **Contrôle serveur** : le créateur d'une DA ne peut jamais être son approbateur (`ApprobationService`). Les actions sensibles vérifient le rôle de l'utilisateur connecté.

## 2. Statuts des documents

| Document | Statuts | Signification |
|---|---|---|
| Demande d'achat | `creee` → `validee` → `soumise` → `approuvee` → `fini` | `creee` : exprimée ; `validee` : validée hiérarchiquement ; `soumise` : offre choisie, en attente de décision finale ; `approuvee` : autorisée par la Direction ; `fini` : entièrement satisfaite (stock et/ou achat) |
| Demande d'achat (rejet) | `rejetee` | Rejetée par la hiérarchie ou la Direction (motif conservé) |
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
