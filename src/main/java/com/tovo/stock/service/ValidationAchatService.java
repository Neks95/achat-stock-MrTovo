package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.PrixSuggestion;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Validation par le service achat des prix estimés et des produits hors catalogue.
 */
@Service
public class ValidationAchatService {

    private final DemandeAchatRepository daRepo;
    private final DemandeAchatDetailRepository detailRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final HistoriqueStatutDaRepository histRepo;
    private final ProduitCandidatRepository candidatRepo;
    private final ArticleRepository articleRepo;
    private final CategorieArticleRepository categorieRepo;
    private final HistoriquePrixArticleRepository histPrixRepo;
    private final ValidationAchatRepository validationRepo;
    private final PrixEstimationService prixEstimationService;
    private final ProduitCandidatService produitCandidatService;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public ValidationAchatService(DemandeAchatRepository daRepo, DemandeAchatDetailRepository detailRepo,
                                  DemandeAchatStatutRepository daStatutRepo, HistoriqueStatutDaRepository histRepo,
                                  ProduitCandidatRepository candidatRepo, ArticleRepository articleRepo,
                                  CategorieArticleRepository categorieRepo, HistoriquePrixArticleRepository histPrixRepo,
                                  ValidationAchatRepository validationRepo, PrixEstimationService prixEstimationService,
                                  ProduitCandidatService produitCandidatService, LookupService lookup,
                                  AuditService auditService, NotificationService notificationService) {
        this.daRepo = daRepo;
        this.detailRepo = detailRepo;
        this.daStatutRepo = daStatutRepo;
        this.histRepo = histRepo;
        this.candidatRepo = candidatRepo;
        this.articleRepo = articleRepo;
        this.categorieRepo = categorieRepo;
        this.histPrixRepo = histPrixRepo;
        this.validationRepo = validationRepo;
        this.prixEstimationService = prixEstimationService;
        this.produitCandidatService = produitCandidatService;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    private void checkAchat(Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat (ou la direction) peut valider les produits et les prix.");
        }
    }

    private DemandeAchat getDa(Integer idDa) {
        return daRepo.findById(idDa).orElseThrow(() -> new IllegalArgumentException("Demande d'achat introuvable."));
    }

    private String statutVal(Integer idDa) {
        return histRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
    }

    private void addHistorique(Integer idDa, String statutVal, String motif) {
        DemandeAchatStatut st = daStatutRepo.findByVal(statutVal)
                .orElseThrow(() -> new IllegalStateException("Statut de DA inconnu : " + statutVal));
        HistoriqueStatutDa h = new HistoriqueStatutDa();
        h.setIdDemandeAchat(idDa);
        h.setIdStatut(st.getId());
        h.setDate(LocalDateTime.now());
        h.setMotif(motif);
        histRepo.save(h);
    }

    private void logValidation(Integer idDa, Integer idDetail, Utilisateur user, String action,
                               String ancienneValeur, String nouvelleValeur, String motif) {
        ValidationAchat v = new ValidationAchat();
        v.setIdDemandeAchat(idDa);
        v.setIdDetail(idDetail);
        v.setIdUtilisateur(user.getIdEmployee());
        v.setAction(action);
        v.setAncienneValeur(ancienneValeur);
        v.setNouvelleValeur(nouvelleValeur);
        v.setMotif(motif);
        v.setDate(LocalDateTime.now());
        validationRepo.save(v);
    }

    public BigDecimal recalculerTotals(Integer idDa) {
        BigDecimal total = BigDecimal.ZERO;
        for (DemandeAchatDetail d : detailRepo.findByIdDemandeAchat(idDa)) {
            if (d.getMontantLigne() != null) total = total.add(d.getMontantLigne());
        }
        DemandeAchat da = getDa(idDa);
        da.setMontant(total.setScale(2, RoundingMode.HALF_UP));
        daRepo.save(da);
        return da.getMontant();
    }

    public boolean toutesLignesPretes(Integer idDa) {
        List<DemandeAchatDetail> details = detailRepo.findByIdDemandeAchat(idDa);
        if (details.isEmpty()) return false;
        for (DemandeAchatDetail d : details) {
            if (d.getIdArticle() == null) return false;
            if (d.getPrixUnitaireEstime() == null || d.getPrixUnitaireEstime().compareTo(BigDecimal.ZERO) < 0) return false;
            if (!"VALIDE_CATALOGUE".equals(d.getPrixStatut()) && !"VALIDE_ACHAT".equals(d.getPrixStatut())) return false;
        }
        return true;
    }

    private void notifierValideeAchat(Integer idDa) {
        DemandeAchat da = getDa(idDa);
        String ref = "DA-" + String.format("%06d", idDa);
        if (lookup.estUtilisateurDirection(da.getIdEmploye())) {
            // DA créée par la Direction Générale : auto-approbation, passage direct à la vérification du stock.
            notificationService.notifierEmploye(da.getIdEmploye(), "VALIDATION_ACHAT",
                    "Produits et prix validés pour " + ref,
                    "Le service achat a validé les produits et les prix : la demande est auto-approuvée (Direction Générale) et attend la vérification du stock.",
                    "/da/" + idDa, ref);
            notificationService.notifierRoles(java.util.List.of("magasinier"), "STOCK_A_VERIFIER",
                    "Demande " + ref + " à vérifier en stock",
                    "Produits et prix validés et demande auto-approuvée : vérifiez le stock disponible.",
                    "/da/" + idDa, ref);
            return;
        }
        notificationService.notifierEmploye(da.getIdEmploye(), "VALIDATION_ACHAT",
                "Produits et prix validés pour " + ref,
                "Le service achat a validé les produits et les prix : la demande passe en validation hiérarchique.",
                "/da/" + idDa, ref);
        notificationService.notifierDepartementParRole(da.getIdDepartement(), "chef_departement", "DA_A_VALIDER",
                "Demande " + ref + " prête pour validation hiérarchique",
                "Les produits et prix ont été validés par le service achat.",
                "/da/" + idDa + "/validation", ref);
    }

    private boolean transitionnerSiPret(Integer idDa, Utilisateur user) {
        if ("en_validation_achat".equals(statutVal(idDa)) && toutesLignesPretes(idDa)) {
            addHistorique(idDa, "validee_achat", "Produits et prix confirmés par le service achat");
            String ref = "DA-" + String.format("%06d", idDa);
            auditService.log(user, "VALIDATION_ACHAT_TERMINEE", "DemandeAchat", idDa, ref,
                    "Validation achat terminée pour " + ref, "en_validation_achat", "validee_achat",
                    "Toutes les lignes disposent d'un article et d'un prix validés");
            DemandeAchat da = getDa(idDa);
            if (lookup.estUtilisateurDirection(da.getIdEmploye())) {
                addHistorique(idDa, "validee", "Auto-approbation : DA créée par la Direction Générale");
                auditService.log(user, "AUTO_APPROBATION_DA", "DemandeAchat", idDa, ref,
                        "Auto-approbation de " + ref + " (validation hiérarchique)", "validee_achat", "validee",
                        "Demande créée par la Direction Générale : validation hiérarchique automatique");
            }
            return true;
        }
        return false;
    }

    // ===================== Validation / modification d'un prix sur article existant =====================
    @Transactional
    public void validerPrixLigne(Integer idDa, Integer idDetail, BigDecimal prix, String motif, Utilisateur user) {
        checkAchat(user);
        DemandeAchat da = getDa(idDa);
        if (!"en_validation_achat".equals(statutVal(idDa))) {
            throw new IllegalStateException("La DA n'est pas en attente de validation achat (statut : " + statutVal(idDa) + ").");
        }
        if (prix == null || prix.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le prix unitaire validé doit être strictement positif.");
        }
        DemandeAchatDetail d = detailRepo.findById(idDetail)
                .orElseThrow(() -> new IllegalArgumentException("Ligne de demande introuvable."));
        if (!Objects.equals(d.getIdDemandeAchat(), idDa)) throw new IllegalArgumentException("Cette ligne n'appartient pas à la DA.");
        if ("NOUVEAU_PRODUIT".equals(d.getTypeLigne()) || d.getIdArticle() == null) {
            throw new IllegalArgumentException("Cette ligne correspond à un nouveau produit : utilisez la validation du produit candidat.");
        }
        BigDecimal ancien = d.getPrixUnitaireEstime();
        d.setPrixUnitaireEstime(prix.setScale(2, RoundingMode.HALF_UP));
        d.setSourcePrix("VALIDE_ACHAT");
        d.setPrixStatut("VALIDE_ACHAT");
        d.setMontantLigne(prix.multiply(BigDecimal.valueOf(d.getQuantite())).setScale(2, RoundingMode.HALF_UP));
        detailRepo.save(d);

        // Mettre à jour le prix de référence du catalogue si l'article n'en avait pas
        Article a = articleRepo.findById(d.getIdArticle()).orElse(null);
        if (a != null && a.getPrixReference() == null) {
            a.setPrixReference(d.getPrixUnitaireEstime());
            a.setSourcePrixReference("MANUEL");
            a.setDateDernierPrix(LocalDateTime.now());
            articleRepo.save(a);
            HistoriquePrixArticle hp = new HistoriquePrixArticle();
            hp.setIdArticle(a.getId());
            hp.setPrixUnitaire(d.getPrixUnitaireEstime());
            hp.setDevise("Ar");
            hp.setSource("MANUEL");
            hp.setTypeDocumentSource("ValidationAchat");
            hp.setIdDocumentSource(idDa);
            hp.setDatePrix(LocalDateTime.now());
            hp.setStatut("VALIDE");
            hp.setIdValideur(user.getIdEmployee());
            hp.setDateValidation(LocalDateTime.now());
            hp.setMotif(motif != null && !motif.isBlank() ? motif.trim() : "Prix validé lors d'une demande d'achat");
            histPrixRepo.save(hp);
        }

        String action = ancien == null || ancien.compareTo(prix) != 0 ? (ancien == null ? "PRIX_VALIDE" : "PRIX_MODIFIE") : "PRIX_VALIDE";
        logValidation(idDa, idDetail, user, action,
                ancien == null ? "aucun" : ancien.toPlainString(), d.getPrixUnitaireEstime().toPlainString(), motif);
        String ref = "DA-" + String.format("%06d", idDa);
        auditService.log(user, "VALIDATION_PRIX_LIGNE", "DemandeAchat", idDa, ref,
                "Validation du prix de « " + lookup.nomArticle(d.getIdArticle()) + " » sur " + ref,
                ancien == null ? "non défini" : ancien.toPlainString(), d.getPrixUnitaireEstime().toPlainString(),
                motif == null ? "" : motif);
        recalculerTotals(idDa);
        if (transitionnerSiPret(idDa, user)) notifierValideeAchat(idDa);
    }

    // ===================== Validation d'un produit candidat (nouveau ou fusion) =====================
    @Transactional
    public void validerCandidat(Integer idDa, Integer idCandidat, String designation, String description,
                                String caracteristiques, Integer idCategorie, String unite,
                                BigDecimal prix, Integer idArticleExistant, String motif, Utilisateur user) {
        checkAchat(user);
        getDa(idDa);
        if (!"en_validation_achat".equals(statutVal(idDa))) {
            throw new IllegalStateException("La DA n'est pas en attente de validation achat (statut : " + statutVal(idDa) + ").");
        }
        ProduitCandidat c = candidatRepo.findById(idCandidat)
                .orElseThrow(() -> new IllegalArgumentException("Produit candidat introuvable."));
        if (c.getIdDemandeAchatDetail() == null) throw new IllegalStateException("Produit candidat déjà traité.");
        DemandeAchatDetail d = detailRepo.findById(c.getIdDemandeAchatDetail())
                .orElseThrow(() -> new IllegalArgumentException("Ligne de demande introuvable."));
        if (!Objects.equals(d.getIdDemandeAchat(), idDa)) throw new IllegalArgumentException("Ce produit candidat n'appartient pas à la DA.");
        if (prix == null || prix.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le prix validé doit être strictement positif.");
        }
        String motifNet = motif == null || motif.isBlank() ? "Validation achat" : motif.trim();

        if (idArticleExistant != null) {
            // Fusion avec un article existant
            Article a = articleRepo.findById(idArticleExistant)
                    .orElseThrow(() -> new IllegalArgumentException("Article existant introuvable."));
            BigDecimal prixFinal = prix.setScale(2, RoundingMode.HALF_UP);
            d.setIdArticle(a.getId());
            d.setTypeLigne("CATALOGUE");
            d.setDesignation(a.getVal());
            d.setDescription(a.getDesce());
            d.setCaracteristiques(a.getCaracteristiques());
            d.setIdCategorie(a.getIdCategorie());
            d.setUnite(a.getUnite() != null ? a.getUnite() : "pièce");
            d.setPrixUnitaireEstime(prixFinal);
            d.setSourcePrix("VALIDE_ACHAT");
            d.setPrixStatut("VALIDE_ACHAT");
            d.setMontantLigne(prixFinal.multiply(BigDecimal.valueOf(d.getQuantite())).setScale(2, RoundingMode.HALF_UP));
            detailRepo.save(d);

            c.setStatut("FUSIONNE");
            c.setIdArticleCree(a.getId());
            c.setIdValideurAchat(user.getIdEmployee());
            c.setDateValidation(LocalDateTime.now());
            c.setMotif(motifNet);
            candidatRepo.save(c);

            logValidation(idDa, d.getId(), user, "PRODUIT_FUSIONNE", c.getDesignation(), a.getVal(), motifNet);
            logValidation(idDa, d.getId(), user, "PRIX_VALIDE",
                    c.getPrixEstime() == null ? "aucun" : c.getPrixEstime().toPlainString(), prixFinal.toPlainString(), motifNet);
            auditService.log(user, "VALIDATION_PRODUIT_CANDIDAT", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                    "Produit candidat fusionné avec l'article existant « " + a.getVal() + " »",
                    c.getDesignation(), a.getVal(), "Prix validé : " + prixFinal.toPlainString() + " Ar");
        } else {
            // Création d'un nouvel article au catalogue
            if (designation == null || designation.isBlank()) throw new IllegalArgumentException("La désignation du produit est obligatoire.");
            String designationNet = designation.trim();
            String norm = PrixEstimationService.normaliser(designationNet);
            var doublon = articleRepo.findByDesignationNormalisee(norm);
            if (doublon.isPresent()) {
                throw new IllegalArgumentException("Un article avec cette désignation existe déjà dans le catalogue (« "
                        + doublon.get().getVal() + " ») : utilisez la fusion avec l'article existant.");
            }
            if (idCategorie != null && categorieRepo.findById(idCategorie).isEmpty()) {
                throw new IllegalArgumentException("Catégorie introuvable.");
            }
            BigDecimal prixFinal = prix.setScale(2, RoundingMode.HALF_UP);
            String uniteFinale = unite != null && !unite.isBlank() ? unite.trim() : "pièce";

            Article a = new Article();
            a.setCodeArticle(genererCodeArticle());
            a.setVal(designationNet);
            a.setDesce(description);
            a.setDesignationNormalisee(norm);
            a.setIdCategorie(idCategorie);
            a.setUnite(uniteFinale);
            a.setCaracteristiques(caracteristiques);
            a.setPrixReference(prixFinal);
            a.setSourcePrixReference("MANUEL");
            a.setDateDernierPrix(LocalDateTime.now());
            a.setActif(true);
            articleRepo.save(a);

            HistoriquePrixArticle hp = new HistoriquePrixArticle();
            hp.setIdArticle(a.getId());
            hp.setPrixUnitaire(prixFinal);
            hp.setDevise("Ar");
            hp.setSource("MANUEL");
            hp.setTypeDocumentSource("ValidationAchat");
            hp.setIdDocumentSource(idDa);
            hp.setDatePrix(LocalDateTime.now());
            hp.setStatut("VALIDE");
            hp.setIdValideur(user.getIdEmployee());
            hp.setDateValidation(LocalDateTime.now());
            hp.setMotif("Création de l'article suite à validation du produit candidat : " + motifNet);
            histPrixRepo.save(hp);

            d.setIdArticle(a.getId());
            d.setTypeLigne("CATALOGUE");
            d.setDesignation(designationNet);
            d.setDescription(description);
            d.setCaracteristiques(caracteristiques);
            d.setIdCategorie(idCategorie);
            d.setUnite(uniteFinale);
            d.setPrixUnitaireEstime(prixFinal);
            d.setSourcePrix("VALIDE_ACHAT");
            d.setPrixStatut("VALIDE_ACHAT");
            d.setMontantLigne(prixFinal.multiply(BigDecimal.valueOf(d.getQuantite())).setScale(2, RoundingMode.HALF_UP));
            detailRepo.save(d);

            c.setDesignation(designationNet);
            c.setDesignationNormalisee(norm);
            c.setDescription(description);
            c.setCaracteristiques(caracteristiques);
            c.setIdCategorie(idCategorie);
            c.setUnite(uniteFinale);
            c.setPrixEstime(prixFinal);
            c.setStatut("VALIDE");
            c.setIdArticleCree(a.getId());
            c.setIdValideurAchat(user.getIdEmployee());
            c.setDateValidation(LocalDateTime.now());
            c.setMotif(motifNet);
            candidatRepo.save(c);

            logValidation(idDa, d.getId(), user, "PRODUIT_VALIDE", c.getDesignation(), a.getVal() + " (" + a.getCodeArticle() + ")", motifNet);
            logValidation(idDa, d.getId(), user, "PRIX_VALIDE",
                    c.getPrixEstime() == null ? "aucun" : c.getPrixEstime().toPlainString(), prixFinal.toPlainString(), motifNet);
            auditService.log(user, "VALIDATION_PRODUIT_CANDIDAT", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                    "Produit candidat validé et intégré au catalogue : " + a.getVal() + " (" + a.getCodeArticle() + ")",
                    c.getDesignation(), a.getCodeArticle(), "Prix de référence : " + prixFinal.toPlainString() + " Ar");
        }
        recalculerTotals(idDa);
        if (transitionnerSiPret(idDa, user)) notifierValideeAchat(idDa);
    }

    private String genererCodeArticle() {
        int max = 0;
        for (Article a : articleRepo.findAll()) {
            String code = a.getCodeArticle();
            if (code != null && code.toUpperCase().startsWith("ART-")) {
                try { max = Math.max(max, Integer.parseInt(code.substring(4))); } catch (Exception ignored) { }
            }
        }
        int next = max + 1;
        while (true) {
            String candidat = String.format("ART-%06d", next++);
            final String c = candidat;
            boolean existe = articleRepo.findAll().stream()
                    .anyMatch(x -> x.getCodeArticle() != null && c.equalsIgnoreCase(x.getCodeArticle()));
            if (!existe) return candidat;
        }
    }

    // ===================== Complément / rejet =====================
    @Transactional
    public void demanderComplement(Integer idDa, Integer idCandidat, String motif, Utilisateur user) {
        checkAchat(user);
        getDa(idDa);
        if (!"en_validation_achat".equals(statutVal(idDa))) {
            throw new IllegalStateException("La DA n'est pas en attente de validation achat.");
        }
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de la demande de complément est obligatoire.");
        ProduitCandidat c = candidatRepo.findById(idCandidat)
                .orElseThrow(() -> new IllegalArgumentException("Produit candidat introuvable."));
        if (c.getIdDemandeAchatDetail() == null) throw new IllegalStateException("Produit candidat déjà traité.");
        DemandeAchatDetail d = detailRepo.findById(c.getIdDemandeAchatDetail()).orElseThrow();
        if (!Objects.equals(d.getIdDemandeAchat(), idDa)) throw new IllegalArgumentException("Ce produit candidat n'appartient pas à la DA.");
        String ancienStatut = c.getStatut();
        c.setStatut("A_COMPLETER");
        c.setMotif(motif.trim());
        c.setIdValideurAchat(user.getIdEmployee());
        candidatRepo.save(c);
        logValidation(idDa, d.getId(), user, "COMPLEMENT_DEMANDE", ancienStatut, "A_COMPLETER", motif.trim());
        addHistorique(idDa, "a_completer", "Complément demandé par le service achat : " + motif.trim());
        auditService.log(user, "COMPLEMENT_DEMANDE", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                "Complément demandé pour le produit candidat « " + c.getDesignation() + " »",
                "en_validation_achat", "a_completer", motif.trim());
        DemandeAchat daC = getDa(idDa);
        String refC = "DA-" + String.format("%06d", idDa);
        notificationService.notifierEmploye(daC.getIdEmploye(), "COMPLEMENT_DEMANDE",
                "Complément demandé sur " + refC,
                "Produit « " + c.getDesignation() + " » : " + motif.trim(),
                "/da/" + idDa + "/completer", refC);
    }

    @Transactional
    public void rejeterCandidat(Integer idDa, Integer idCandidat, String motif, Utilisateur user) {
        checkAchat(user);
        getDa(idDa);
        if (!"en_validation_achat".equals(statutVal(idDa))) {
            throw new IllegalStateException("La DA n'est pas en attente de validation achat.");
        }
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de rejet est obligatoire.");
        ProduitCandidat c = candidatRepo.findById(idCandidat)
                .orElseThrow(() -> new IllegalArgumentException("Produit candidat introuvable."));
        if (c.getIdDemandeAchatDetail() == null) throw new IllegalStateException("Produit candidat déjà traité.");
        DemandeAchatDetail d = detailRepo.findById(c.getIdDemandeAchatDetail())
                .orElseThrow(() -> new IllegalArgumentException("Ligne de demande introuvable."));
        if (!Objects.equals(d.getIdDemandeAchat(), idDa)) throw new IllegalArgumentException("Ce produit candidat n'appartient pas à la DA.");
        Integer idDetail = d.getId();
        String ancienneDesignation = c.getDesignation();

        c.setIdDemandeAchatDetail(null);
        c.setStatut("REJETE");
        c.setIdValideurAchat(user.getIdEmployee());
        c.setDateValidation(LocalDateTime.now());
        c.setMotif(motif.trim());
        candidatRepo.save(c);
        detailRepo.delete(d);
        detailRepo.flush();

        logValidation(idDa, null, user, "PRODUIT_REJETE", ancienneDesignation + " (ligne #" + idDetail + ")", "rejeté", motif.trim());
        auditService.log(user, "REJET_PRODUIT_CANDIDAT", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                "Rejet du produit candidat « " + ancienneDesignation + " »", "en_validation_achat", "ligne supprimée", motif.trim());
        List<DemandeAchatDetail> restants = detailRepo.findByIdDemandeAchat(idDa);
        if (restants.isEmpty()) {
            addHistorique(idDa, "rejetee", "Toutes les lignes ont été rejetées par le service achat : " + motif.trim());
            DemandeAchat da = getDa(idDa);
            da.setMontant(BigDecimal.ZERO);
            daRepo.save(da);
            auditService.log(user, "REJET_DA", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                    "Toutes les lignes rejetées : DA rejetée", "en_validation_achat", "rejetee", motif.trim());
            DemandeAchat daR = getDa(idDa);
            String refR = "DA-" + String.format("%06d", idDa);
            notificationService.notifierEmploye(daR.getIdEmploye(), "DA_REJETEE", "Demande " + refR + " rejetée",
                    "Toutes les lignes ont été rejetées par le service achat : " + motif.trim(), "/da/" + idDa, refR);
        } else {
            recalculerTotals(idDa);
            if (transitionnerSiPret(idDa, user)) notifierValideeAchat(idDa);
        }
    }

    // ===================== Complément fourni par le demandeur =====================
    @Transactional
    public void completerCandidats(Integer idDa, Forms.CompleterForm form, Utilisateur user) {
        DemandeAchat da = getDa(idDa);
        if (!"a_completer".equals(statutVal(idDa))) {
            throw new IllegalStateException("Cette demande n'est pas en attente de complément.");
        }
        boolean createur = Objects.equals(da.getIdEmploye(), user.getIdEmployee());
        String role = lookup.roleVal(user.getIdRole());
        if (!createur && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le demandeur (ou la direction) peut compléter cette demande.");
        }
        if (form.getCandidats() == null || form.getCandidats().isEmpty()) {
            throw new IllegalArgumentException("Aucun produit à compléter.");
        }
        int modifies = 0;
        for (Forms.LigneCandidat lc : form.getCandidats()) {
            if (lc.getIdCandidat() == null) continue;
            ProduitCandidat c = candidatRepo.findById(lc.getIdCandidat()).orElse(null);
            if (c == null || c.getIdDemandeAchatDetail() == null) continue;
            DemandeAchatDetail d = detailRepo.findById(c.getIdDemandeAchatDetail()).orElse(null);
            if (d == null || !Objects.equals(d.getIdDemandeAchat(), idDa)) continue;
            if (lc.getDesignation() != null && !lc.getDesignation().isBlank()) c.setDesignation(lc.getDesignation().trim());
            c.setDesignationNormalisee(PrixEstimationService.normaliser(c.getDesignation()));
            c.setDescription(lc.getDescription());
            c.setCaracteristiques(lc.getCaracteristiques());
            c.setReferenceProduit(lc.getReferenceProduit());
            c.setLienProduit(lc.getLienProduit());
            c.setIdCategorie(lc.getIdCategorie());
            if (lc.getUnite() != null && !lc.getUnite().isBlank()) c.setUnite(lc.getUnite().trim());
            if (lc.getQuantite() != null && lc.getQuantite() > 0) {
                c.setQuantite(lc.getQuantite());
                d.setQuantite(lc.getQuantite());
            }
            BigDecimal indicatif = "SAISI_DEMANDEUR".equals(c.getSourcePrixEstime()) ? c.getPrixEstime() : null;
            PrixSuggestion sugg = prixEstimationService.proposerPourNouveauProduit(c.getDesignation(), c.getIdCategorie(), indicatif);
            c.setPrixEstime(sugg.getPrix());
            c.setSourcePrixEstime(sugg.getSource());
            c.setStatut("EN_ATTENTE");
            c.setMotif(null);
            candidatRepo.save(c);

            d.setDesignation(c.getDesignation());
            d.setDescription(c.getDescription());
            d.setCaracteristiques(c.getCaracteristiques());
            d.setReferenceProduit(c.getReferenceProduit());
            d.setLienProduit(c.getLienProduit());
            d.setIdCategorie(c.getIdCategorie());
            d.setUnite(c.getUnite());
            d.setPrixUnitaireEstime(sugg.getPrix());
            d.setSourcePrix(sugg.getSource());
            d.setPrixStatut(sugg.getStatut());
            d.setMontantLigne(sugg.getPrix() != null ? sugg.getPrix().multiply(BigDecimal.valueOf(d.getQuantite())).setScale(2, RoundingMode.HALF_UP) : null);
            detailRepo.save(d);
            logValidation(idDa, d.getId(), user, "COMPLEMENT_FOURNI", "A_COMPLETER", "EN_ATTENTE",
                    "Complément fourni par le demandeur");
            modifies++;
        }
        if (modifies == 0) throw new IllegalArgumentException("Aucun produit candidat n'a pu être complété.");
        recalculerTotals(idDa);
        addHistorique(idDa, "en_validation_achat", "Complément fourni par le demandeur");
        auditService.log(user, "COMPLEMENT_FOURNI", "DemandeAchat", idDa, "DA-" + String.format("%06d", idDa),
                "Complément fourni par le demandeur pour " + modifies + " produit(s)", "a_completer", "en_validation_achat", null);
        String refComp = "DA-" + String.format("%06d", idDa);
        notificationService.notifierRoles(java.util.List.of("achat"), "COMPLEMENT_FOURNI",
                "Complément fourni pour " + refComp,
                "Le demandeur a complété les informations produit : validation achat à reprendre.",
                "/da/" + idDa + "/validation-achat", refComp);
    }
}
