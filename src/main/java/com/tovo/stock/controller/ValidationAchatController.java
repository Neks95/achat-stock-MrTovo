package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.*;

@Controller
public class ValidationAchatController {

    private final DemandeAchatService daService;
    private final ValidationAchatService validationService;
    private final ProduitCandidatService candidatService;
    private final ProduitCandidatRepository candidatRepo;
    private final DemandeAchatDetailRepository detailRepo;
    private final ArticleRepository articleRepo;
    private final CategorieArticleRepository categorieRepo;
    private final ValidationAchatRepository validationRepo;
    private final PrixEstimationService prixEstimationService;
    private final LookupService lookup;
    private final AccesService acces;

    public ValidationAchatController(DemandeAchatService daService, ValidationAchatService validationService,
                                     ProduitCandidatService candidatService, ProduitCandidatRepository candidatRepo,
                                     DemandeAchatDetailRepository detailRepo, ArticleRepository articleRepo,
                                     CategorieArticleRepository categorieRepo, ValidationAchatRepository validationRepo,
                                     PrixEstimationService prixEstimationService, LookupService lookup,
                                     AccesService acces) {
        this.daService = daService;
        this.validationService = validationService;
        this.candidatService = candidatService;
        this.candidatRepo = candidatRepo;
        this.detailRepo = detailRepo;
        this.articleRepo = articleRepo;
        this.categorieRepo = categorieRepo;
        this.validationRepo = validationRepo;
        this.prixEstimationService = prixEstimationService;
        this.lookup = lookup;
        this.acces = acces;
    }

    private void populateValidationModel(Model model, Integer idDa) {
        DemandeAchat da = daService.get(idDa);
        List<DemandeAchatDetail> details = daService.details(idDa);
        Map<Integer, ProduitCandidat> candidats = new LinkedHashMap<>();
        Map<Integer, List<Article>> suggestions = new LinkedHashMap<>();
        for (DemandeAchatDetail d : details) {
            ProduitCandidat c = candidatService.parDetail(d.getId());
            if (c != null) {
                candidats.put(d.getId(), c);
                suggestions.put(c.getId(), prixEstimationService.suggestionsDoublons(c.getDesignation()));
            }
        }
        model.addAttribute("da", da);
        model.addAttribute("details", details);
        model.addAttribute("candidats", candidats);
        model.addAttribute("suggestions", suggestions);
        model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
        model.addAttribute("articles", articleRepo.findByActifTrueOrderByValAsc());
        model.addAttribute("statutVal", daService.statutVal(idDa));
        model.addAttribute("validationsAchat", validationRepo.findByIdDemandeAchatOrderByDateDescIdDesc(idDa));
        model.addAttribute("total", da.getMontant());
    }

    @GetMapping("/da/{id}/validation-achat")
    public String validationForm(@PathVariable Integer id,
                                 @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                 Model model, RedirectAttributes ra) {
        if (!acces.peutValiderAchat(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut valider les produits et les prix.");
            return "redirect:/da/" + id;
        }
        populateValidationModel(model, id);
        return "da-validation-achat";
    }

    private String redirigerApresValidation(Integer idDa, RedirectAttributes ra, String successMsg) {
        ra.addFlashAttribute("success", successMsg);
        String st = daService.statutVal(idDa);
        if ("en_validation_achat".equals(st)) return "redirect:/da/" + idDa + "/validation-achat";
        return "redirect:/da/" + idDa;
    }

    @PostMapping("/da/{id}/validation-achat/ligne/{idDetail}")
    public String validerPrixLigne(@PathVariable Integer id, @PathVariable Integer idDetail,
                                   @RequestParam BigDecimal prix,
                                   @RequestParam(required = false) String motif,
                                   @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                   Model model, RedirectAttributes ra) {
        if (!acces.peutValiderAchat(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut valider les produits et les prix.");
            return "redirect:/da/" + id;
        }
        try {
            validationService.validerPrixLigne(id, idDetail, prix, motif, user);
            return redirigerApresValidation(id, ra, "Prix validé pour la ligne.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateValidationModel(model, id);
            return "da-validation-achat";
        }
    }

    @PostMapping("/da/{id}/validation-achat/candidat/{idCandidat}/valider")
    public String validerCandidat(@PathVariable Integer id, @PathVariable Integer idCandidat,
                                  @RequestParam(required = false) String designation,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) String caracteristiques,
                                  @RequestParam(required = false) Integer idCategorie,
                                  @RequestParam(required = false) String unite,
                                  @RequestParam(required = false) BigDecimal prix,
                                  @RequestParam(required = false) Integer idArticleExistant,
                                  @RequestParam(required = false) String motif,
                                  @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                  Model model, RedirectAttributes ra) {
        if (!acces.peutValiderAchat(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut valider les produits et les prix.");
            return "redirect:/da/" + id;
        }
        try {
            if (idArticleExistant != null) {
                // Fusion : désignation/catégorie reprises de l'article existant, pas du formulaire
                validationService.validerCandidat(id, idCandidat, null, null, null, null, null, prix, idArticleExistant, motif, user);
            } else {
                validationService.validerCandidat(id, idCandidat, designation, description, caracteristiques,
                        idCategorie, unite, prix, null, motif, user);
            }
            return redirigerApresValidation(id, ra, "Produit candidat et prix validés.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateValidationModel(model, id);
            return "da-validation-achat";
        }
    }

    @PostMapping("/da/{id}/validation-achat/candidat/{idCandidat}/complement")
    public String demanderComplement(@PathVariable Integer id, @PathVariable Integer idCandidat,
                                     @RequestParam(required = false) String motif,
                                     @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                     Model model, RedirectAttributes ra) {
        if (!acces.peutValiderAchat(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut demander un complément.");
            return "redirect:/da/" + id;
        }
        try {
            validationService.demanderComplement(id, idCandidat, motif, user);
            ra.addFlashAttribute("success", "Complément demandé au demandeur : la DA passe au statut « à compléter ».");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateValidationModel(model, id);
            return "da-validation-achat";
        }
    }

    @PostMapping("/da/{id}/validation-achat/candidat/{idCandidat}/rejeter")
    public String rejeterCandidat(@PathVariable Integer id, @PathVariable Integer idCandidat,
                                  @RequestParam(required = false) String motif,
                                  @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                  Model model, RedirectAttributes ra) {
        if (!acces.peutValiderAchat(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut rejeter un produit candidat.");
            return "redirect:/da/" + id;
        }
        try {
            validationService.rejeterCandidat(id, idCandidat, motif, user);
            ra.addFlashAttribute("success", "Produit candidat rejeté.");
            String st = daService.statutVal(id);
            if ("en_validation_achat".equals(st)) return "redirect:/da/" + id + "/validation-achat";
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateValidationModel(model, id);
            return "da-validation-achat";
        }
    }

    // ===================== Complément par le demandeur =====================
    private void populateCompleterModel(Model model, Integer idDa, Forms.CompleterForm form) {
        model.addAttribute("da", daService.get(idDa));
        model.addAttribute("statutVal", daService.statutVal(idDa));
        model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
        model.addAttribute("form", form);
        model.addAttribute("details", daService.details(idDa));
        Map<Integer, ProduitCandidat> candidats = new LinkedHashMap<>();
        for (DemandeAchatDetail d : daService.details(idDa)) {
            ProduitCandidat c = candidatService.parDetail(d.getId());
            if (c != null) candidats.put(d.getId(), c);
        }
        model.addAttribute("candidats", candidats);
    }

    @GetMapping("/da/{id}/completer")
    public String completerForm(@PathVariable Integer id,
                                @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                Model model, RedirectAttributes ra) {
        DemandeAchat da = daService.get(id);
        String st = daService.statutVal(id);
        String role = lookup.roleVal(user.getIdRole());
        if (!Objects.equals(da.getIdEmploye(), user.getIdEmployee()) && !"direction".equals(role)) {
            ra.addFlashAttribute("error", "Seul le demandeur (ou la direction) peut compléter cette demande.");
            return "redirect:/da/" + id;
        }
        if (!"a_completer".equals(st)) {
            ra.addFlashAttribute("error", "Cette demande n'est pas en attente de complément.");
            return "redirect:/da/" + id;
        }
        Forms.CompleterForm form = new Forms.CompleterForm();
        for (DemandeAchatDetail d : daService.details(id)) {
            ProduitCandidat c = candidatService.parDetail(d.getId());
            if (c != null && "A_COMPLETER".equals(c.getStatut())) {
                Forms.LigneCandidat lc = new Forms.LigneCandidat();
                lc.setIdCandidat(c.getId());
                lc.setIdDetail(d.getId());
                lc.setDesignation(c.getDesignation());
                lc.setDescription(c.getDescription());
                lc.setCaracteristiques(c.getCaracteristiques());
                lc.setReferenceProduit(c.getReferenceProduit());
                lc.setLienProduit(c.getLienProduit());
                lc.setIdCategorie(c.getIdCategorie());
                lc.setUnite(c.getUnite());
                lc.setQuantite(c.getQuantite());
                form.getCandidats().add(lc);
            }
        }
        populateCompleterModel(model, id, form);
        return "da-completer";
    }

    @PostMapping("/da/{id}/completer")
    public String completer(@PathVariable Integer id,
                            @ModelAttribute("form") Forms.CompleterForm form,
                            @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                            Model model, RedirectAttributes ra) {
        DemandeAchat daControle = daService.get(id);
        String roleCreateur = lookup.roleVal(user.getIdRole());
        if (!Objects.equals(daControle.getIdEmploye(), user.getIdEmployee()) && !"direction".equals(roleCreateur)) {
            ra.addFlashAttribute("error", "Seul le demandeur (ou la direction) peut compléter cette demande.");
            return "redirect:/da/" + id;
        }
        try {
            validationService.completerCandidats(id, form, user);
            ra.addFlashAttribute("success", "Complément envoyé : la DA repasse en validation achat.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateCompleterModel(model, id, form);
            return "da-completer";
        }
    }
}
