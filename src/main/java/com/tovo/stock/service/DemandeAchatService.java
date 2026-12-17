package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.PrixSuggestion;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DemandeAchatService {

    private final DemandeAchatRepository daRepo;
    private final DemandeAchatDetailRepository detailRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final HistoriqueStatutDaRepository histRepo;
    private final PrioriteRepository prioriteRepo;
    private final TypePrioriteRepository typePrioriteRepo;
    private final HistoriquePrioriteRepository histPrioRepo;
    private final StockService stockService;
    private final TypeStockRepository typeStockRepo;
    private final LookupService lookup;
    private final ApprobationService approbationService;
    private final AuditService auditService;
    private final ArticleRepository articleRepo;
    private final ProduitCandidatService produitCandidatService;
    private final PrixEstimationService prixEstimationService;
    private final NotificationService notificationService;
    private final CentreCoutRepository centreCoutRepo;

    public DemandeAchatService(DemandeAchatRepository daRepo, DemandeAchatDetailRepository detailRepo,
                               DemandeAchatStatutRepository daStatutRepo, HistoriqueStatutDaRepository histRepo,
                               PrioriteRepository prioriteRepo, TypePrioriteRepository typePrioriteRepo,
                               HistoriquePrioriteRepository histPrioRepo, StockService stockService,
                               TypeStockRepository typeStockRepo, LookupService lookup,
                               ApprobationService approbationService, AuditService auditService,
                               ArticleRepository articleRepo, ProduitCandidatService produitCandidatService,
                               PrixEstimationService prixEstimationService, NotificationService notificationService,
                               CentreCoutRepository centreCoutRepo) {
        this.daRepo = daRepo;
        this.detailRepo = detailRepo;
        this.daStatutRepo = daStatutRepo;
        this.histRepo = histRepo;
        this.prioriteRepo = prioriteRepo;
        this.typePrioriteRepo = typePrioriteRepo;
        this.histPrioRepo = histPrioRepo;
        this.stockService = stockService;
        this.typeStockRepo = typeStockRepo;
        this.lookup = lookup;
        this.approbationService = approbationService;
        this.auditService = auditService;
        this.articleRepo = articleRepo;
        this.produitCandidatService = produitCandidatService;
        this.prixEstimationService = prixEstimationService;
        this.notificationService = notificationService;
        this.centreCoutRepo = centreCoutRepo;
    }

    public DemandeAchat get(Integer id) {
        return daRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Demande d'achat introuvable."));
    }

    public List<DemandeAchatDetail> details(Integer idDa) {
        return detailRepo.findByIdDemandeAchat(idDa);
    }

    public List<HistoriqueStatutDa> historique(Integer idDa) {
        return histRepo.findByIdDemandeAchatOrderByDateAscIdAsc(idDa);
    }

    public String statutVal(Integer idDa) {
        return histRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
    }

    public Integer statutId(Integer idDa) {
        return histRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(HistoriqueStatutDa::getIdStatut).orElse(null);
    }

    public Priorite getPriorite(Integer idDa) {
        return prioriteRepo.findByIdDemandeAchat(idDa).orElseGet(() -> {
            Priorite p = new Priorite();
            p.setIdDemandeAchat(idDa);
            return prioriteRepo.save(p);
        });
    }

    public List<HistoriquePriorite> historiquePriorite(Integer idDa) {
        return histPrioRepo.findByIdDemandeOrderByDateDescIdDesc(idDa);
    }

    private DemandeAchatStatut statutByVal(String val) {
        return daStatutRepo.findByVal(val)
                .orElseThrow(() -> new IllegalStateException("Statut de DA inconnu : " + val));
    }

    private void addHistorique(Integer idDa, String statutVal, String motif) {
        HistoriqueStatutDa h = new HistoriqueStatutDa();
        h.setIdDemandeAchat(idDa);
        h.setIdStatut(statutByVal(statutVal).getId());
        h.setDate(LocalDateTime.now());
        h.setMotif(motif);
        histRepo.save(h);
    }

    @Transactional
    public Integer createDA(Forms.DaForm form, Utilisateur user) {
        if (user == null || user.getIdEmployee() == null) {
            throw new IllegalArgumentException("Utilisateur non identifié.");
        }
        if (form.getDateSouhaitee() == null) throw new IllegalArgumentException("La date souhaitée est obligatoire.");
        if (form.getIdCentreCout() == null) {
            throw new IllegalArgumentException("Le centre de coût est obligatoire.");
        }
        CentreCout centreCout = centreCoutRepo.findById(form.getIdCentreCout())
                .orElseThrow(() -> new IllegalArgumentException("Centre de coût introuvable."));
        if (Boolean.FALSE.equals(centreCout.getActif())) {
            throw new IllegalArgumentException("Le centre de coût « " + centreCout.getCode() + " » est inactif.");
        }
        if (form.getJustification() == null || form.getJustification().isBlank()) {
            throw new IllegalArgumentException("La justification est obligatoire.");
        }
        List<Forms.LigneDa> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getQuantite() != null && l.getQuantite() > 0
                        && ("NOUVEAU_PRODUIT".equals(l.getTypeLigne())
                        ? (l.getDesignation() != null && !l.getDesignation().isBlank())
                        : l.getIdArticle() != null))
                .toList();
        if (lignes.isEmpty()) throw new IllegalArgumentException("La demande doit contenir au moins un article ou un nouveau produit.");
        Set<Integer> seenArticles = new HashSet<>();
        Set<String> seenNouveaux = new HashSet<>();
        for (Forms.LigneDa l : lignes) {
            if ("NOUVEAU_PRODUIT".equals(l.getTypeLigne())) {
                String norm = PrixEstimationService.normaliser(l.getDesignation());
                if (norm.isEmpty()) throw new IllegalArgumentException("La désignation du nouveau produit est obligatoire.");
                if (!seenNouveaux.add(norm)) {
                    throw new IllegalArgumentException("Le nouveau produit « " + l.getDesignation().trim()
                            + " » apparaît plusieurs fois dans la demande.");
                }
            } else {
                if (!seenArticles.add(l.getIdArticle())) {
                    throw new IllegalArgumentException("Un même article ne peut apparaître qu'une seule fois dans la demande.");
                }
            }
        }
        String roleCreateur = lookup.roleVal(user.getIdRole());
        if (!List.of("direction", "employee", "representant_departement", "chef_service", "chef_departement").contains(roleCreateur)) {
            throw new IllegalStateException("Votre rôle ne permet pas de créer une demande d'achat.");
        }
        boolean autoApprouvee = "direction".equals(roleCreateur);
        Integer idDept = lookup.departementDeEmploye(user.getIdEmployee());
        if (idDept == null) throw new IllegalStateException("Impossible de déterminer le département du demandeur.");

        DemandeAchat da = new DemandeAchat();
        da.setIdEmploye(user.getIdEmployee());
        da.setIdDepartement(idDept);
        da.setDateSouhaitee(form.getDateSouhaitee());
        da.setMontant(BigDecimal.ZERO);
        da.setIdCentreCout(centreCout.getId());
        da.setJustification(form.getJustification().trim());
        da.setDateCreation(LocalDateTime.now());
        daRepo.save(da);

        BigDecimal total = BigDecimal.ZERO;
        boolean validationAchatRequise = false;
        for (Forms.LigneDa l : lignes) {
            DemandeAchatDetail d = new DemandeAchatDetail();
            d.setIdDemandeAchat(da.getId());
            d.setQuantite(l.getQuantite());
            d.setQuantiteLivree(0);
            if ("NOUVEAU_PRODUIT".equals(l.getTypeLigne())) {
                String designation = l.getDesignation().trim();
                String norm = PrixEstimationService.normaliser(designation);
                var existant = articleRepo.findByDesignationNormalisee(norm);
                if (existant.isPresent()) {
                    throw new IllegalArgumentException("Le produit « " + designation + " » existe déjà dans le catalogue sous « "
                            + existant.get().getVal() + " » : sélectionnez l'article existant.");
                }
                if (l.getPrixIndicatif() != null && l.getPrixIndicatif().compareTo(BigDecimal.ZERO) < 0) {
                    throw new IllegalArgumentException("Le prix indicatif ne peut pas être négatif.");
                }
                PrixSuggestion sugg = prixEstimationService.proposerPourNouveauProduit(designation, l.getIdCategorie(), l.getPrixIndicatif());
                d.setTypeLigne("NOUVEAU_PRODUIT");
                d.setIdArticle(null);
                d.setDesignation(designation);
                d.setDescription(l.getDescription());
                d.setCaracteristiques(l.getCaracteristiques());
                d.setReferenceProduit(l.getReferenceProduit());
                d.setLienProduit(l.getLienProduit());
                d.setIdCategorie(l.getIdCategorie());
                d.setUnite(l.getUnite() != null && !l.getUnite().isBlank() ? l.getUnite().trim() : "pièce");
                d.setPrixUnitaireEstime(sugg.getPrix());
                d.setSourcePrix(sugg.getSource());
                d.setPrixStatut(sugg.getStatut());
                d.setMontantLigne(sugg.getPrix() != null
                        ? sugg.getPrix().multiply(BigDecimal.valueOf(l.getQuantite())).setScale(2, java.math.RoundingMode.HALF_UP) : null);
                detailRepo.save(d);
                ProduitCandidat candidat = produitCandidatService.creerCandidat(d, l, sugg);
                auditService.log(user, "PRODUIT_CANDIDAT_CREE", "ProduitCandidat", candidat.getId(),
                        "CAND-" + String.format("%06d", candidat.getId()),
                        "Nouveau produit proposé : " + designation, null, sugg.getStatut(),
                        "DA-" + String.format("%06d", da.getId()) + " ; " + sugg.getJustification());
                validationAchatRequise = true;
            } else {
                Article article = articleRepo.findById(l.getIdArticle())
                        .orElseThrow(() -> new IllegalArgumentException("Article introuvable (id=" + l.getIdArticle() + ")."));
                if (Boolean.FALSE.equals(article.getActif())) {
                    throw new IllegalArgumentException("L'article « " + article.getVal() + " » est inactif et ne peut plus être demandé.");
                }
                PrixSuggestion sugg = prixEstimationService.proposerPourArticle(article);
                d.setTypeLigne("CATALOGUE");
                d.setIdArticle(article.getId());
                d.setDesignation(article.getVal());
                d.setDescription(article.getDesce());
                d.setIdCategorie(article.getIdCategorie());
                d.setUnite(article.getUnite());
                d.setPrixUnitaireEstime(sugg.getPrix());
                d.setSourcePrix(sugg.getSource());
                d.setPrixStatut(sugg.getStatut());
                d.setMontantLigne(sugg.getPrix() != null
                        ? sugg.getPrix().multiply(BigDecimal.valueOf(l.getQuantite())).setScale(2, java.math.RoundingMode.HALF_UP) : null);
                detailRepo.save(d);
                if (!"VALIDE_CATALOGUE".equals(sugg.getStatut())) validationAchatRequise = true;
            }
            if (d.getMontantLigne() != null) total = total.add(d.getMontantLigne());
        }
        da.setMontant(total.setScale(2, java.math.RoundingMode.HALF_UP));
        daRepo.save(da);
        String statutInitial = validationAchatRequise ? "en_validation_achat" : "creee";
        addHistorique(da.getId(), statutInitial,
                validationAchatRequise ? "Produit(s) ou prix à valider par le service achat" : null);
        Priorite p = new Priorite();
        p.setIdDemandeAchat(da.getId());
        prioriteRepo.save(p);
        String ref = "DA-" + String.format("%06d", da.getId());
        auditService.log(user, "CREATION_DA", "DemandeAchat", da.getId(), ref,
                "Création de la demande d'achat " + ref, null, statutInitial,
                "Montant estimé " + da.getMontant().toPlainString() + " Ar ; centre de coût " + centreCout.getCode()
                        + (validationAchatRequise ? " ; validation achat requise" : ""));
        if (validationAchatRequise) {
            notificationService.notifierRoles(java.util.List.of("achat"), "DA_VALIDATION_ACHAT",
                    "Validation achat requise : " + ref,
                    "Un produit hors catalogue ou un prix estimé doit être confirmé par le service achat.",
                    "/da/" + da.getId() + "/validation-achat", ref);
        } else if (autoApprouvee) {
            // Règle métier : une DA créée par la Direction Générale est auto-approuvée (validation hiérarchique ignorée).
            addHistorique(da.getId(), "validee", "Auto-approbation : DA créée par la Direction Générale");
            auditService.log(user, "AUTO_APPROBATION_DA", "DemandeAchat", da.getId(), ref,
                    "Auto-approbation de " + ref + " (validation hiérarchique)", "creee", "validee",
                    "Demande créée par la Direction Générale : validation hiérarchique automatique");
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_VALIDEE", "Demande " + ref + " auto-approuvée",
                    "Votre demande d'achat a été validée automatiquement (créée par la Direction Générale) : vérification du stock requise.",
                    "/da/" + da.getId(), ref);
            notificationService.notifierRoles(java.util.List.of("magasinier"), "STOCK_A_VERIFIER",
                    "Demande " + ref + " à vérifier en stock",
                    "La demande a été auto-approuvée : vérifiez le stock disponible.",
                    "/da/" + da.getId(), ref);
        } else {
            notificationService.notifierDepartementParRole(da.getIdDepartement(), "chef_departement", "DA_A_VALIDER",
                    "Nouvelle demande d'achat à valider : " + ref,
                    lookup.nomEmploye(da.getIdEmploye()) + " a soumis une demande d'un montant estimé de "
                            + da.getMontant().toPlainString() + " Ar.",
                    "/da/" + da.getId() + "/validation", ref);
        }
        return da.getId();
    }

    public Page<DemandeAchat> rechercher(String q, Integer statutId, Integer departementId, int page, int size) {
        return rechercher(q, statutId, departementId, null, page, size);
    }

    /**
     * Recherche paginée des DA avec périmètre optionnel par employé (utilisé pour l'employé simple).
     */
    public Page<DemandeAchat> rechercher(String q, Integer statutId, Integer departementId, Integer idEmploye,
                                         int page, int size) {
        List<DemandeAchat> all = new ArrayList<>(daRepo.findAll());
        all.sort(Comparator.comparing(DemandeAchat::getDateCreation, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(DemandeAchat::getId, Comparator.reverseOrder()));
        String query = q == null ? "" : q.trim().toLowerCase();
        List<DemandeAchat> filtered = all.stream().filter(d -> {
            if (statutId != null && !Objects.equals(statutId(d.getId()), statutId)) return false;
            if (departementId != null && !Objects.equals(d.getIdDepartement(), departementId)) return false;
            if (idEmploye != null && !Objects.equals(d.getIdEmploye(), idEmploye)) return false;
            if (!query.isEmpty()) {
                String num = String.format("da-%06d", d.getId());
                String hay = (num + " " + String.valueOf(d.getJustification()) + " "
                        + lookup.libelleCentreCout(d.getIdCentreCout()) + " " + lookup.nomEmploye(d.getIdEmploye()) + " "
                        + lookup.nomDepartement(d.getIdDepartement())).toLowerCase();
                if (!hay.contains(query)) return false;
            }
            return true;
        }).toList();
        int safeSize = size <= 0 ? 10 : size;
        int total = filtered.size();
        int from = Math.min(Math.max(page, 0) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return new PageImpl<>(filtered.subList(from, to), PageRequest.of(Math.max(page, 0), safeSize), total);
    }

    @Transactional
    public void validationHierarchique(Integer idDa, Utilisateur user, boolean validee, String motif) {
        DemandeAchat da = get(idDa);
        String role = lookup.roleVal(user.getIdRole());
        if (!"chef_departement".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul un chef de département (ou la direction) peut valider hiérarchiquement une DA.");
        }
        String statutActuel = statutVal(idDa);
        if (!"creee".equals(statutActuel) && !"validee_achat".equals(statutActuel)) {
            throw new IllegalStateException("La demande n'est pas en attente de validation hiérarchique (statut actuel : " + statutActuel + ").");
        }
        List<DemandeAchatDetail> detailsValidation = detailRepo.findByIdDemandeAchat(idDa);
        if (detailsValidation.isEmpty()) throw new IllegalStateException("La demande ne contient aucune ligne.");
        boolean apresValidationAchat = "validee_achat".equals(statutActuel);
        for (DemandeAchatDetail d : detailsValidation) {
            if (d.getIdArticle() == null) {
                throw new IllegalStateException("Toutes les lignes doivent être rattachées à un article validé (validation achat requise).");
            }
            boolean prixOk = "VALIDE_CATALOGUE".equals(d.getPrixStatut()) || "VALIDE_ACHAT".equals(d.getPrixStatut());
            if (apresValidationAchat) {
                if (d.getPrixUnitaireEstime() == null || !prixOk) {
                    throw new IllegalStateException("Toutes les lignes doivent avoir un produit et un prix validés par le service achat.");
                }
            } else if (d.getPrixStatut() != null && !prixOk) {
                throw new IllegalStateException("Toutes les lignes avec un prix estimé doivent être validées par le service achat.");
            }
        }
        if ("chef_departement".equals(role)) {
            Integer deptUser = lookup.departementDeEmploye(user.getIdEmployee());
            if (!Objects.equals(deptUser, da.getIdDepartement())) {
                throw new IllegalStateException("Vous ne pouvez valider que les demandes de votre département.");
            }
        }
        String motifFinal = (motif == null || motif.isBlank())
                ? (validee ? "Validée par la hiérarchie" : "Rejetée par la hiérarchie") : motif.trim();
        approbationService.validerHierarchie(da, user.getIdEmployee(), validee, motifFinal);
        addHistorique(idDa, validee ? "validee" : "rejetee", motifFinal);
        String ref = "DA-" + String.format("%06d", idDa);
        auditService.log(user, "VALIDATION_HIERARCHIQUE", "DemandeAchat", idDa, ref,
                (validee ? "Validation hiérarchique de " : "Rejet hiérarchique de ") + ref,
                statutActuel, validee ? "validee" : "rejetee", "Motif : " + motifFinal);
        if (validee) {
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_VALIDEE", "Demande " + ref + " validée",
                    "Votre demande d'achat a été validée hiérarchiquement et attend la vérification du stock.",
                    "/da/" + idDa, ref);
            notificationService.notifierRoles(java.util.List.of("magasinier"), "STOCK_A_VERIFIER",
                    "Demande " + ref + " à vérifier en stock",
                    "La demande a été validée hiérarchiquement : vérifiez le stock disponible.",
                    "/da/" + idDa, ref);
        } else {
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_REJETEE", "Demande " + ref + " rejetée",
                    "Motif : " + motifFinal, "/da/" + idDa, ref);
        }
    }

    @Transactional
    public String verifierStock(Integer idDa, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"magasinier".equals(role) && !"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul un magasinier (service achat) peut vérifier le stock d'une DA.");
        }
        DemandeAchat da = get(idDa);
        String st = statutVal(idDa);
        if (!"validee".equals(st)) {
            throw new IllegalStateException("La DA doit être validée hiérarchiquement avant la vérification du stock (statut : " + st + ").");
        }
        TypeStock dispo = typeStockRepo.findByVal("disponible")
                .orElseThrow(() -> new IllegalStateException("Type de stock 'disponible' introuvable."));
        String etatAvant = st;
        List<DemandeAchatDetail> details = details(idDa);
        int totalLivre = 0;
        int reliquatTotal = 0;
        LocalDateTime now = LocalDateTime.now();
        for (DemandeAchatDetail d : details) {
            int reliquat = d.getQuantite() - d.getQuantiteLivree();
            if (reliquat <= 0) continue;
            int dispoQte = stockService.stockDisponible(d.getIdArticle());
            int aLivrer = Math.min(reliquat, dispoQte);
            if (aLivrer > 0) {
                stockService.mouvementStock(d.getIdArticle(), dispo.getId(), "sortie", aLivrer,
                        "Vérification stock DA-" + String.format("%06d", idDa) + " : livraison sur stock disponible", now);
                d.setQuantiteLivree(d.getQuantiteLivree() + aLivrer);
                detailRepo.save(d);
                totalLivre += aLivrer;
            }
            reliquatTotal += (d.getQuantite() - d.getQuantiteLivree());
        }
        boolean toutLivre = details.stream().allMatch(d -> d.getQuantiteLivree() >= d.getQuantite());
        String ref = "DA-" + String.format("%06d", idDa);
        if (toutLivre) {
            addHistorique(idDa, "fini", "Tous les articles sont livrés depuis le stock disponible.");
            String msg = "Tous les articles sont livrés depuis le stock. La DA passe au statut « fini ».";
            auditService.log(user, "VERIFICATION_STOCK", "DemandeAchat", idDa, ref,
                    "Vérification du stock pour " + ref, etatAvant, "fini", msg);
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_FINIE", "Demande " + ref + " terminée",
                    msg, "/da/" + idDa, ref);
            return msg;
        }
        String msg = totalLivre + " unité(s) livrée(s) depuis le stock disponible. Reliquat restant : "
                + reliquatTotal + " unité(s) à consulter auprès des fournisseurs (proforma).";
        auditService.log(user, "VERIFICATION_STOCK", "DemandeAchat", idDa, ref,
                "Vérification du stock pour " + ref, etatAvant, statutVal(idDa), msg);
        notificationService.notifierEmploye(da.getIdEmploye(), "VERIFICATION_STOCK",
                "Vérification du stock effectuée sur " + ref, msg, "/da/" + idDa, ref);
        if (!toutLivre) {
            notificationService.notifierRoles(java.util.List.of("achat"), "RELIQUAT_A_CONSULTER",
                    "Reliquat à consulter pour " + ref, msg, "/da/" + idDa, ref);
        }
        return msg;
    }

    private Integer typePrioriteId(String val) {
        return typePrioriteRepo.findByVal(val)
                .orElseThrow(() -> new IllegalStateException("Type de priorité inconnu : " + val)).getId();
    }

    private void addHistPriorite(Integer idDa, Integer idEmployee, String typeVal, String valeur) {
        HistoriquePriorite h = new HistoriquePriorite();
        h.setIdDemande(idDa);
        h.setIdEmployee(idEmployee);
        h.setIdType(typePrioriteId(typeVal));
        h.setDate(LocalDateTime.now());
        h.setValeur(valeur);
        histPrioRepo.save(h);
    }

    @Transactional
    public void addDeliveryPriority(Integer idDa, Utilisateur user, Integer delaiLivraison) {
        if (delaiLivraison == null || delaiLivraison <= 0) {
            throw new IllegalArgumentException("Le délai de livraison doit être strictement positif (en jours).");
        }
        DemandeAchat da = get(idDa);
        String role = lookup.roleVal(user.getIdRole());
        boolean demandeur = Objects.equals(da.getIdEmploye(), user.getIdEmployee());
        if (!demandeur && !"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le demandeur, le service achat ou la direction peut saisir la priorité de livraison.");
        }
        String st = statutVal(idDa);
        if (List.of("fini", "rejetee").contains(st)) {
            throw new IllegalStateException("Impossible de modifier la priorité d'une DA au statut « " + st + " ».");
        }
        Priorite p = getPriorite(idDa);
        String ancien = p.getDelaiLivraison() == null ? null : p.getDelaiLivraison() + " jours";
        p.setDelaiLivraison(delaiLivraison);
        prioriteRepo.save(p);
        addHistPriorite(idDa, user.getIdEmployee(), "livraison", String.valueOf(delaiLivraison));
        auditService.log(user, "PRIORITE_LIVRAISON", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                "Priorité de livraison de DA-" + String.format("%06d", idDa), ancien, delaiLivraison + " jours",
                "Délai de livraison maximum accepté");
    }

    @Transactional
    public void addPricePriority(Integer idDa, Utilisateur user, BigDecimal prix, Integer delaiPaiement) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"finance".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service finance peut saisir les priorités prix et paiement.");
        }
        if (prix == null || prix.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le prix maximum doit être strictement positif.");
        }
        if (delaiPaiement == null || delaiPaiement <= 0) {
            throw new IllegalArgumentException("Le délai de paiement doit être strictement positif (en jours).");
        }
        DemandeAchat da = get(idDa);
        String st = statutVal(idDa);
        if (List.of("fini", "rejetee").contains(st)) {
            throw new IllegalStateException("Impossible de modifier la priorité d'une DA au statut « " + st + " ».");
        }
        Priorite p = getPriorite(idDa);
        String ancien = (p.getPrix() == null ? "non défini" : p.getPrix().stripTrailingZeros().toPlainString() + " Ar")
                + " / " + (p.getDelaiPaiement() == null ? "non défini" : p.getDelaiPaiement() + " jours");
        p.setPrix(prix);
        p.setDelaiPaiement(delaiPaiement);
        prioriteRepo.save(p);
        addHistPriorite(idDa, user.getIdEmployee(), "prix", prix.stripTrailingZeros().toPlainString());
        addHistPriorite(idDa, user.getIdEmployee(), "paiement", String.valueOf(delaiPaiement));
        auditService.log(user, "PRIORITE_PRIX_PAIEMENT", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                "Priorités prix et paiement de DA-" + String.format("%06d", idDa), ancien,
                prix.stripTrailingZeros().toPlainString() + " Ar / " + delaiPaiement + " jours",
                "Confirmation de la disponibilité budgétaire et priorité de trésorerie");
    }

    @Transactional
    public int mediatorPriority(Integer idDa, Utilisateur user, BigDecimal prix, Integer delaiLivraison, Integer delaiPaiement) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"direction".equals(role)) {
            throw new IllegalStateException("Seule la Direction Générale peut arbitrer les priorités.");
        }
        if (prix == null || prix.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("Prix invalide.");
        if (delaiLivraison == null || delaiLivraison <= 0) throw new IllegalArgumentException("Délai de livraison invalide.");
        if (delaiPaiement == null || delaiPaiement <= 0) throw new IllegalArgumentException("Délai de paiement invalide.");
        DemandeAchat da = get(idDa);
        String st = statutVal(idDa);
        if (List.of("fini", "rejetee").contains(st)) {
            throw new IllegalStateException("Impossible de modifier la priorité d'une DA au statut « " + st + " ».");
        }
        Priorite p = getPriorite(idDa);
        String avant = "prix=" + (p.getPrix() == null ? "non défini" : p.getPrix().stripTrailingZeros().toPlainString())
                + ", livraison=" + (p.getDelaiLivraison() == null ? "non défini" : p.getDelaiLivraison())
                + ", paiement=" + (p.getDelaiPaiement() == null ? "non défini" : p.getDelaiPaiement());
        int changes = 0;
        if (p.getPrix() == null || p.getPrix().compareTo(prix) != 0) {
            p.setPrix(prix);
            if (p.getPrix() != null) addHistPriorite(idDa, user.getIdEmployee(), "prix", prix.stripTrailingZeros().toPlainString());
            changes++;
        }
        if (p.getDelaiLivraison() == null || !p.getDelaiLivraison().equals(delaiLivraison)) {
            p.setDelaiLivraison(delaiLivraison);
            addHistPriorite(idDa, user.getIdEmployee(), "livraison", String.valueOf(delaiLivraison));
            changes++;
        }
        if (p.getDelaiPaiement() == null || !p.getDelaiPaiement().equals(delaiPaiement)) {
            p.setDelaiPaiement(delaiPaiement);
            addHistPriorite(idDa, user.getIdEmployee(), "paiement", String.valueOf(delaiPaiement));
            changes++;
        }
        prioriteRepo.save(p);
        String apres = "prix=" + prix.stripTrailingZeros().toPlainString() + ", livraison=" + delaiLivraison
                + ", paiement=" + delaiPaiement;
        if (changes > 0) {
            auditService.log(user, "MEDIATION_PRIORITE", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                    "Médiation des priorités de DA-" + String.format("%06d", idDa), avant, apres,
                    changes + " priorité(s) modifiée(s) et historisée(s)");
        }
        return changes;
    }

    @Transactional
    public void approuver(Integer idDa, Utilisateur user, boolean approuvee, String motif) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"direction".equals(role)) {
            throw new IllegalStateException("Seule la Direction Générale peut approuver ou rejeter une DA.");
        }
        DemandeAchat da = get(idDa);
        if (!"soumise".equals(statutVal(idDa))) {
            throw new IllegalStateException("La DA n'est pas en attente d'approbation (statut actuel : " + statutVal(idDa) + ").");
        }
        String motifFinal = motif == null ? null : motif.trim();
        if (!approuvee && (motifFinal == null || motifFinal.isBlank())) {
            throw new IllegalArgumentException("Le motif de rejet est obligatoire.");
        }
        String etatAvant = statutVal(idDa);
        approbationService.approuverDirection(da, user.getIdEmployee(), approuvee, motifFinal);
        String motifHist = approuvee ? (motifFinal == null || motifFinal.isBlank() ? "Approuvée par la Direction Générale" : motifFinal) : motifFinal;
        addHistorique(idDa, approuvee ? "approuvee" : "rejetee", motifHist);
        String ref = "DA-" + String.format("%06d", idDa);
        auditService.log(user, "APPROBATION_DA", "DemandeAchat", idDa, ref,
                (approuvee ? "Approbation finale de " : "Rejet final de ") + ref,
                etatAvant, approuvee ? "approuvee" : "rejetee", "Motif : " + motifHist);
        if (approuvee) {
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_APPROUVEE", "Demande " + ref + " approuvée",
                    "Votre demande d'achat a été approuvée par la Direction Générale.", "/da/" + idDa, ref);
            notificationService.notifierRoles(java.util.List.of("achat"), "DA_APPROUVEE",
                    "Commande à créer pour " + ref, "La DA est approuvée : créez le bon de commande.",
                    "/bc/form?daId=" + idDa, ref);
        } else {
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_REJETEE", "Demande " + ref + " rejetée",
                    "Motif : " + motifHist, "/da/" + idDa, ref);
        }
    }
}
