package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.Article;
import com.tovo.stock.entity.HistoriquePrixArticle;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.ArticleRepository;
import com.tovo.stock.repository.CategorieArticleRepository;
import com.tovo.stock.repository.HistoriquePrixArticleRepository;
import com.tovo.stock.service.AuditService;
import com.tovo.stock.service.LookupService;
import com.tovo.stock.service.PrixEstimationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Catalogue des articles : consultation, fiche et modification des prix (service achat / direction).
 */
@Controller
public class ArticleController {

    private final ArticleRepository articleRepo;
    private final CategorieArticleRepository categorieRepo;
    private final HistoriquePrixArticleRepository histPrixRepo;
    private final PrixEstimationService prixEstimationService;
    private final AuditService auditService;
    private final LookupService lookup;

    public ArticleController(ArticleRepository articleRepo, CategorieArticleRepository categorieRepo,
                             HistoriquePrixArticleRepository histPrixRepo, PrixEstimationService prixEstimationService,
                             AuditService auditService, LookupService lookup) {
        this.articleRepo = articleRepo;
        this.categorieRepo = categorieRepo;
        this.histPrixRepo = histPrixRepo;
        this.prixEstimationService = prixEstimationService;
        this.auditService = auditService;
        this.lookup = lookup;
    }

    private boolean peutModifier(Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        return "achat".equals(role) || "direction".equals(role);
    }

    @GetMapping("/articles")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer categorieId,
                       Model model) {
        String query = q == null ? "" : q.trim().toLowerCase();
        List<Article> all = new ArrayList<>(articleRepo.findAll());
        List<Article> filtered = all.stream().filter(a -> {
            if (categorieId != null && !Objects.equals(a.getIdCategorie(), categorieId)) return false;
            if (!query.isEmpty()) {
                String hay = (String.valueOf(a.getVal()) + " " + String.valueOf(a.getCodeArticle()) + " "
                        + String.valueOf(a.getDesignationNormalisee()) + " " + String.valueOf(a.getDesce())).toLowerCase();
                if (!hay.contains(query)) return false;
            }
            return true;
        }).sorted(Comparator.comparing(a -> a.getVal() == null ? "" : a.getVal().toLowerCase())).toList();
        model.addAttribute("articles", filtered);
        model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
        model.addAttribute("q", q);
        model.addAttribute("categorieId", categorieId);
        return "article-list";
    }

    @GetMapping("/articles/{id}")
    public String editForm(@PathVariable Integer id,
                           @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                           Model model, RedirectAttributes ra) {
        if (!peutModifier(user)) {
            ra.addFlashAttribute("error", "La modification du catalogue est réservée au service achat (ou à la direction).");
            return "redirect:/articles";
        }
        Article a = articleRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Article introuvable."));
        model.addAttribute("article", a);
        model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
        model.addAttribute("historiquePrix", histPrixRepo.findByIdArticleOrderByDatePrixDescIdDesc(id));
        model.addAttribute("peutModifier", true);
        return "article-form";
    }

    @PostMapping("/articles/{id}/update")
    public String update(@PathVariable Integer id,
                         @RequestParam String designation,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) String caracteristiques,
                         @RequestParam(required = false) Integer idCategorie,
                         @RequestParam(required = false) String unite,
                         @RequestParam(required = false) BigDecimal prixReference,
                         @RequestParam(defaultValue = "true") Boolean actif,
                         @RequestParam(required = false) String motif,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!peutModifier(user)) {
            ra.addFlashAttribute("error", "Modification du catalogue non autorisée.");
            return "redirect:/articles";
        }
        Article a = articleRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Article introuvable."));
        try {
            if (designation == null || designation.isBlank()) throw new IllegalArgumentException("La désignation est obligatoire.");
            String designationNet = designation.trim();
            String norm = PrixEstimationService.normaliser(designationNet);
            var doublon = articleRepo.findByDesignationNormalisee(norm);
            if (doublon.isPresent() && !doublon.get().getId().equals(id)) {
                throw new IllegalArgumentException("Un article avec cette désignation existe déjà : " + doublon.get().getVal());
            }
            if (prixReference != null && prixReference.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Le prix de référence ne peut pas être négatif.");
            }
            a.setVal(designationNet);
            a.setDesignationNormalisee(norm);
            a.setDesce(description);
            a.setCaracteristiques(caracteristiques);
            a.setIdCategorie(idCategorie);
            a.setUnite(unite != null && !unite.isBlank() ? unite.trim() : "pièce");
            a.setActif(actif == null ? Boolean.TRUE : actif);
            modifierPrixInterne(a, prixReference, motif, user, true);
            articleRepo.save(a);
            ra.addFlashAttribute("success", "Article mis à jour.");
            return "redirect:/articles/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("article", a);
            model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
            model.addAttribute("historiquePrix", histPrixRepo.findByIdArticleOrderByDatePrixDescIdDesc(id));
            model.addAttribute("peutModifier", true);
            return "article-form";
        }
    }

    @PostMapping("/articles/{id}/prix")
    public String modifierPrix(@PathVariable Integer id,
                               @RequestParam BigDecimal prix,
                               @RequestParam(required = false) String motif,
                               @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                               RedirectAttributes ra) {
        if (!peutModifier(user)) {
            ra.addFlashAttribute("error", "Modification du prix non autorisée.");
            return "redirect:/articles";
        }
        try {
            Article a = articleRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Article introuvable."));
            if (prix == null || prix.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Le prix doit être positif ou nul.");
            }
            modifierPrixInterne(a, prix, motif, user, false);
            articleRepo.save(a);
            ra.addFlashAttribute("success", "Prix de « " + a.getVal() + " » mis à jour : "
                    + lookup.fmtMontant(a.getPrixReference()) + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/articles";
    }

    private void modifierPrixInterne(Article a, BigDecimal nouveauPrix, String motif, Utilisateur user, boolean dejaSauve) {
        BigDecimal ancien = a.getPrixReference();
        BigDecimal prixNet = nouveauPrix == null ? null : nouveauPrix.setScale(2, RoundingMode.HALF_UP);
        boolean change = (ancien == null && prixNet != null)
                || (ancien != null && prixNet == null)
                || (ancien != null && prixNet != null && ancien.compareTo(prixNet) != 0);
        if (!change) return;
        if (prixNet != null && prixNet.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Le prix ne peut pas être négatif.");
        }
        a.setPrixReference(prixNet);
        a.setSourcePrixReference(prixNet == null ? null : "MANUEL");
        a.setDateDernierPrix(prixNet == null ? null : LocalDateTime.now());
        if (prixNet != null) {
            HistoriquePrixArticle hp = new HistoriquePrixArticle();
            hp.setIdArticle(a.getId());
            hp.setPrixUnitaire(prixNet);
            hp.setDevise("Ar");
            hp.setSource("MANUEL");
            hp.setTypeDocumentSource("Catalogue");
            hp.setIdDocumentSource(a.getId());
            hp.setDatePrix(LocalDateTime.now());
            hp.setStatut("VALIDE");
            hp.setIdValideur(user.getIdEmployee());
            hp.setDateValidation(LocalDateTime.now());
            hp.setMotif(motif != null && !motif.isBlank() ? motif.trim() : "Modification manuelle du prix de référence");
            histPrixRepo.save(hp);
        }
        auditService.log(user, "MODIFICATION_PRIX_ARTICLE", "Article", a.getId(),
                a.getCodeArticle() != null ? a.getCodeArticle() : "ART-" + a.getId(),
                "Modification du prix de référence de « " + a.getVal() + " »",
                ancien == null ? "non défini" : ancien.toPlainString(),
                prixNet == null ? "non défini" : prixNet.toPlainString(),
                motif != null && !motif.isBlank() ? motif.trim() : "Modification manuelle via le catalogue");
    }
}
