package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.OffreScore;
import com.tovo.stock.dto.PrixSuggestion;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.ApprobationService;
import com.tovo.stock.service.DemandeAchatService;
import com.tovo.stock.service.LookupService;
import com.tovo.stock.service.ProformaService;
import com.tovo.stock.service.SuiviService;
import com.tovo.stock.service.ProduitCandidatService;
import com.tovo.stock.service.PrixEstimationService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Controller
public class DaController {

    private final DemandeAchatService daService;
    private final ProformaService proformaService;
    private final ApprobationService approbationService;
    private final LookupService lookup;
    private final DemandeAchatStatutRepository statutRepo;
    private final DepartementRepository departementRepo;
    private final ArticleRepository articleRepo;
    private final ProformaRepository proformaRepo;
    private final BonDeCommandeRepository bcRepo;
    private final SeuilApprobationRepository seuilRepo;
    private final HistoriqueStatutDaRepository histRepo;
    private final CategorieArticleRepository categorieRepo;
    private final ProduitCandidatService produitCandidatService;
    private final PrixEstimationService prixEstimationService;
    private final ValidationAchatRepository validationAchatRepo;
    private final CentreCoutRepository centreCoutRepo;
    private final AccesService acces;
    private final SuiviService suiviService;

    public DaController(DemandeAchatService daService, ProformaService proformaService,
                        ApprobationService approbationService, LookupService lookup,
                        DemandeAchatStatutRepository statutRepo, DepartementRepository departementRepo,
                        ArticleRepository articleRepo, ProformaRepository proformaRepo,
                        BonDeCommandeRepository bcRepo, SeuilApprobationRepository seuilRepo,
                        HistoriqueStatutDaRepository histRepo, CategorieArticleRepository categorieRepo,
                        ProduitCandidatService produitCandidatService, PrixEstimationService prixEstimationService,
                        ValidationAchatRepository validationAchatRepo, CentreCoutRepository centreCoutRepo,
                        AccesService acces, SuiviService suiviService) {
        this.daService = daService;
        this.proformaService = proformaService;
        this.approbationService = approbationService;
        this.lookup = lookup;
        this.statutRepo = statutRepo;
        this.departementRepo = departementRepo;
        this.articleRepo = articleRepo;
        this.proformaRepo = proformaRepo;
        this.bcRepo = bcRepo;
        this.seuilRepo = seuilRepo;
        this.histRepo = histRepo;
        this.categorieRepo = categorieRepo;
        this.produitCandidatService = produitCandidatService;
        this.prixEstimationService = prixEstimationService;
        this.validationAchatRepo = validationAchatRepo;
        this.centreCoutRepo = centreCoutRepo;
        this.acces = acces;
        this.suiviService = suiviService;
    }

    @GetMapping("/da")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer statutId,
                       @RequestParam(required = false) Integer departementId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model) {
        boolean toutes = acces.peutVoirToutesDa(user);
        Integer idEmploye = null;
        List<Departement> departementsVisibles;
        if (toutes) {
            departementsVisibles = departementRepo.findAll();
        } else if ("employee".equals(acces.role(user))) {
            idEmploye = user.getIdEmployee();
            departementId = null;
            departementsVisibles = List.of();
        } else {
            Integer dept = acces.departement(user);
            departementId = dept != null ? dept : -1;
            Integer deptFiltre = dept;
            departementsVisibles = dept == null ? List.of() : departementRepo.findAll().stream()
                    .filter(d -> Objects.equals(d.getId(), deptFiltre)).toList();
        }
        Page<DemandeAchat> resultats = daService.rechercher(q, statutId, departementId, idEmploye, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("statuts", statutRepo.findAll());
        model.addAttribute("departements", departementsVisibles);
        model.addAttribute("filtreDepartementAutorise", toutes);
        model.addAttribute("peutExporterDa", toutes);
        model.addAttribute("q", q);
        model.addAttribute("statutId", statutId);
        model.addAttribute("departementId", departementId);
        model.addAttribute("size", size);
        return "da-list";
    }

    @GetMapping("/da/form")
    public String form(@SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutCreerDa(user)) {
            ra.addFlashAttribute("error", "Votre rôle ne permet pas de créer une demande d'achat.");
            return "redirect:/da";
        }
        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(7));
        form.getLignes().add(new Forms.LigneDa());
        model.addAttribute("form", form);
        populateFormModel(model);
        return "da-form";
    }

    private void populateFormModel(Model model) {
        model.addAttribute("articles", articleRepo.findByActifTrueOrderByValAsc());
        model.addAttribute("categories", categorieRepo.findAllByOrderByLibelleAsc());
        model.addAttribute("centres", centreCoutRepo.findByActifTrueOrderByCodeAsc());
    }

    @GetMapping("/da/prix-propose")
    @ResponseBody
    public Map<String, Object> prixPropose(@RequestParam Integer idArticle) {
        Map<String, Object> res = new LinkedHashMap<>();
        Article a = articleRepo.findById(idArticle).orElse(null);
        if (a == null || Boolean.FALSE.equals(a.getActif())) {
            res.put("error", "Article introuvable ou inactif");
            return res;
        }
        PrixSuggestion s = prixEstimationService.proposerPourArticle(a);
        res.put("articleId", a.getId());
        res.put("designation", a.getVal());
        res.put("unite", a.getUnite() != null ? a.getUnite() : "pièce");
        res.put("categorieId", a.getIdCategorie());
        res.put("prix", s.getPrix());
        res.put("source", s.getSource());
        res.put("statut", s.getStatut());
        res.put("justification", s.getJustification());
        res.put("dateReference", s.getDateReference() != null ? lookup.formatDateTime(s.getDateReference()) : null);
        return res;
    }

    @GetMapping("/da/prix-propose-produit")
    @ResponseBody
    public Map<String, Object> prixProposeProduit(@RequestParam(required = false) String designation,
                                                  @RequestParam(required = false) Integer idCategorie,
                                                  @RequestParam(required = false) java.math.BigDecimal prixIndicatif) {
        Map<String, Object> res = new LinkedHashMap<>();
        PrixSuggestion s = prixEstimationService.proposerPourNouveauProduit(designation, idCategorie, prixIndicatif);
        res.put("prix", s.getPrix());
        res.put("source", s.getSource());
        res.put("statut", s.getStatut());
        res.put("justification", s.getJustification());
        List<Map<String, Object>> suggestions = new ArrayList<>();
        if (designation != null && !designation.isBlank()) {
            for (Article a : prixEstimationService.suggestionsDoublons(designation)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", a.getId());
                m.put("val", a.getVal());
                m.put("unite", a.getUnite());
                m.put("prixReference", a.getPrixReference());
                suggestions.add(m);
            }
        }
        res.put("suggestions", suggestions);
        return res;
    }

    @PostMapping("/da/create")
    public String create(@ModelAttribute("form") Forms.DaForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!acces.peutCreerDa(user)) {
            ra.addFlashAttribute("error", "Votre rôle ne permet pas de créer une demande d'achat.");
            return "redirect:/da";
        }
        try {
            Integer id = daService.createDA(form, user);
            ra.addFlashAttribute("success", "Demande d'achat DA-" + String.format("%06d", id) + " créée avec succès.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model);
            return "da-form";
        }
    }

    @GetMapping("/da/{id}")
    public String fiche(@PathVariable Integer id,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        DemandeAchat da = daService.get(id);
        if (!acces.peutVoirDa(user, da)) {
            ra.addFlashAttribute("error", "Vous n'êtes pas autorisé à consulter cette demande d'achat.");
            return "redirect:/da";
        }
        boolean voirProformas = acces.peutVoirProformas(user);
        boolean voirBcs = acces.peutVoirBc(user);
        model.addAttribute("peutVoirProformas", voirProformas);
        model.addAttribute("peutVoirBc", voirBcs);
        model.addAttribute("da", da);
        model.addAttribute("details", daService.details(id));
        model.addAttribute("historique", daService.historique(id));
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("histPrio", daService.historiquePriorite(id));
        model.addAttribute("proformas", voirProformas ? proformaService.parDemande(id) : List.of());
        model.addAttribute("steps", approbationService.steps(id));
        model.addAttribute("bcs", voirBcs ? bcRepo.findByIdDemandeAchatOrderByIdDesc(id) : List.of());
        model.addAttribute("suivi", suiviService.build(da));
        String statutVal = daService.statutVal(id);
        model.addAttribute("statutVal", statutVal);
        Map<Integer, ProduitCandidat> candidats = new LinkedHashMap<>();
        int nbPrixAValider = 0;
        boolean montantComplet = true;
        boolean suiviPrix = "en_validation_achat".equals(statutVal) || "a_completer".equals(statutVal) || "validee_achat".equals(statutVal);
        for (DemandeAchatDetail det : daService.details(id)) {
            ProduitCandidat cand = produitCandidatService.parDetail(det.getId());
            if (cand != null) candidats.put(det.getId(), cand);
            if (!suiviPrix && det.getPrixStatut() == null) continue; // lignes historiques sans suivi de prix
            if (det.getPrixUnitaireEstime() == null) {
                montantComplet = false;
                if (!"fini".equals(statutVal) && !"rejetee".equals(statutVal)) nbPrixAValider++;
            } else if (!"VALIDE_CATALOGUE".equals(det.getPrixStatut()) && !"VALIDE_ACHAT".equals(det.getPrixStatut())
                    && !"fini".equals(statutVal) && !"rejetee".equals(statutVal)) {
                nbPrixAValider++;
            }
        }
        model.addAttribute("candidats", candidats);
        model.addAttribute("validationsAchat", validationAchatRepo.findByIdDemandeAchatOrderByDateDescIdDesc(id));
        model.addAttribute("nbPrixAValider", nbPrixAValider);
        model.addAttribute("montantComplet", montantComplet);
        return "da-fiche";
    }

    @GetMapping("/da/{id}/validation")
    public String validationForm(@PathVariable Integer id,
                                 @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                 Model model, RedirectAttributes ra) {
        DemandeAchat da = daService.get(id);
        if (!acces.peutValiderHierarchie(user, da)) {
            ra.addFlashAttribute("error", "Seul le chef du département concerné (ou la direction) peut valider cette demande.");
            return "redirect:/da/" + id;
        }
        model.addAttribute("da", da);
        model.addAttribute("statutVal", daService.statutVal(id));
        model.addAttribute("steps", approbationService.steps(id));
        model.addAttribute("seuils", seuilRepo.findByActifTrueOrderByNiveauAsc());
        return "da-validation-hierarchique";
    }

    @PostMapping("/da/{id}/validation")
    public String validation(@PathVariable Integer id,
                             @RequestParam String decision,
                             @RequestParam(required = false) String motif,
                             @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                             Model model, RedirectAttributes ra) {
        boolean validee = "validee".equalsIgnoreCase(decision);
        DemandeAchat daControle = daService.get(id);
        if (!acces.peutValiderHierarchie(user, daControle)) {
            ra.addFlashAttribute("error", "Seul le chef du département concerné (ou la direction) peut valider cette demande.");
            return "redirect:/da/" + id;
        }
        try {
            daService.validationHierarchique(id, user, validee, motif);
            ra.addFlashAttribute("success", validee ? "Validation hiérarchique enregistrée : DA validée."
                    : "Validation hiérarchique enregistrée : DA rejetée.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            DemandeAchat da = daService.get(id);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("da", da);
            model.addAttribute("statutVal", daService.statutVal(id));
            model.addAttribute("steps", approbationService.steps(id));
            model.addAttribute("seuils", seuilRepo.findByActifTrueOrderByNiveauAsc());
            return "da-validation-hierarchique";
        }
    }

    @GetMapping("/da/verifier-stock")
    public String verifierStockList(@SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                    Model model, RedirectAttributes ra) {
        if (!acces.peutGererStockDa(user)) {
            ra.addFlashAttribute("error", "La vérification du stock est réservée au magasinier, au service achat et à la direction.");
            return "redirect:/";
        }
        Integer statutValidee = statutRepo.findByVal("validee").map(DemandeAchatStatut::getId).orElse(-1);
        model.addAttribute("das", daService.rechercher(null, statutValidee, null, 0, 200).getContent());
        return "da-verifier-stock";
    }

    @PostMapping("/da/{id}/verifier-stock")
    public String verifierStock(@PathVariable Integer id,
                                @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                RedirectAttributes ra) {
        try {
            String msg = daService.verifierStock(id, user);
            ra.addFlashAttribute("success", msg);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/da/" + id;
    }

    // ----- Priorités -----
    @GetMapping("/da/{id}/priorite-livraison")
    public String prioriteLivraisonForm(@PathVariable Integer id,
                                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                       Model model, RedirectAttributes ra) {
        DemandeAchat da = daService.get(id);
        if (!acces.peutModifierPrioriteLivraison(user, da)) {
            ra.addFlashAttribute("error", "Seul le demandeur, le service achat ou la direction peut modifier la priorité de livraison.");
            return "redirect:/da/" + id;
        }
        model.addAttribute("da", da);
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("statutVal", daService.statutVal(id));
        return "da-priorite-livraison";
    }

    @PostMapping("/da/{id}/priorite-livraison")
    public String prioriteLivraison(@PathVariable Integer id,
                                    @RequestParam Integer delaiLivraison,
                                    @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                    Model model, RedirectAttributes ra) {
        if (!acces.peutModifierPrioriteLivraison(user, daService.get(id))) {
            ra.addFlashAttribute("error", "Seul le demandeur, le service achat ou la direction peut modifier la priorité de livraison.");
            return "redirect:/da/" + id;
        }
        try {
            daService.addDeliveryPriority(id, user, delaiLivraison);
            ra.addFlashAttribute("success", "Priorité de livraison enregistrée (" + delaiLivraison + " jours).");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("da", daService.get(id));
            model.addAttribute("priorite", daService.getPriorite(id));
            model.addAttribute("statutVal", daService.statutVal(id));
            return "da-priorite-livraison";
        }
    }

    @GetMapping("/da/{id}/priorite-prix")
    public String prioritePrixForm(@PathVariable Integer id,
                                   @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                   Model model, RedirectAttributes ra) {
        if (!acces.peutModifierPrioritePrix(user)) {
            ra.addFlashAttribute("error", "Seul le service finance (ou la direction) peut modifier les priorités prix et paiement.");
            return "redirect:/da/" + id;
        }
        model.addAttribute("da", daService.get(id));
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("statutVal", daService.statutVal(id));
        return "da-priorite-prix";
    }

    @PostMapping("/da/{id}/priorite-prix")
    public String prioritePrix(@PathVariable Integer id,
                               @RequestParam BigDecimal prix,
                               @RequestParam Integer delaiPaiement,
                               @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                               Model model, RedirectAttributes ra) {
        if (!acces.peutModifierPrioritePrix(user)) {
            ra.addFlashAttribute("error", "Seul le service finance (ou la direction) peut modifier les priorités prix et paiement.");
            return "redirect:/da/" + id;
        }
        try {
            daService.addPricePriority(id, user, prix, delaiPaiement);
            ra.addFlashAttribute("success", "Priorités prix et paiement enregistrées.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("da", daService.get(id));
            model.addAttribute("priorite", daService.getPriorite(id));
            model.addAttribute("statutVal", daService.statutVal(id));
            return "da-priorite-prix";
        }
    }

    @GetMapping("/da/{id}/priorite-mediateur")
    public String mediateurForm(@PathVariable Integer id,
                                @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                Model model, RedirectAttributes ra) {
        if (!acces.peutMedier(user)) {
            ra.addFlashAttribute("error", "Seule la Direction Générale peut arbitrer les priorités.");
            return "redirect:/da/" + id;
        }
        model.addAttribute("da", daService.get(id));
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("statutVal", daService.statutVal(id));
        return "da-priorite-mediateur";
    }

    @PostMapping("/da/{id}/priorite-mediateur")
    public String mediateur(@PathVariable Integer id,
                            @RequestParam BigDecimal prix,
                            @RequestParam Integer delaiLivraison,
                            @RequestParam Integer delaiPaiement,
                            @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                            Model model, RedirectAttributes ra) {
        if (!acces.peutMedier(user)) {
            ra.addFlashAttribute("error", "Seule la Direction Générale peut arbitrer les priorités.");
            return "redirect:/da/" + id;
        }
        try {
            int changes = daService.mediatorPriority(id, user, prix, delaiLivraison, delaiPaiement);
            ra.addFlashAttribute("success", changes == 0 ? "Aucune priorité modifiée."
                    : "Médiation enregistrée : " + changes + " priorité(s) modifiée(s) et historisée(s).");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("da", daService.get(id));
            model.addAttribute("priorite", daService.getPriorite(id));
            model.addAttribute("statutVal", daService.statutVal(id));
            return "da-priorite-mediateur";
        }
    }

    // ----- Proposition / choix de l'offre -----
    private void populatePropositionModel(Model model, Integer id) {
        DemandeAchat da = daService.get(id);
        model.addAttribute("da", da);
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("proformas", proformaService.parDemande(id));
        model.addAttribute("statutVal", daService.statutVal(id));
        try {
            model.addAttribute("offres", proformaService.suggererMeilleureOffre(id));
        } catch (RuntimeException e) {
            model.addAttribute("offres", new ArrayList<OffreScore>());
            if (!model.containsAttribute("error")) model.addAttribute("error", e.getMessage());
        }
    }

    @GetMapping("/da/{id}/proposition")
    public String proposition(@PathVariable Integer id,
                              @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                              Model model, RedirectAttributes ra) {
        if (!acces.peutChoisirOffre(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut consulter et choisir les offres.");
            return "redirect:/da/" + id;
        }
        populatePropositionModel(model, id);
        return "da-proposition";
    }

    @PostMapping("/da/{id}/proposition")
    public String sendChoice(@PathVariable Integer id,
                             @RequestParam Integer idProforma,
                             @RequestParam(required = false) String motif,
                             @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                             Model model, RedirectAttributes ra) {
        if (!acces.peutChoisirOffre(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut choisir une offre.");
            return "redirect:/da/" + id;
        }
        try {
            proformaService.sendChoice(id, idProforma, user, motif);
            ra.addFlashAttribute("success", "Choix de l'offre enregistré : la DA est soumise pour approbation.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populatePropositionModel(model, id);
            return "da-proposition";
        }
    }

    // ----- Approbation direction -----
    private void populateApprobationModel(Model model, Integer id) {
        DemandeAchat da = daService.get(id);
        model.addAttribute("da", da);
        model.addAttribute("priorite", daService.getPriorite(id));
        model.addAttribute("proformas", proformaService.parDemande(id));
        model.addAttribute("statutVal", daService.statutVal(id));
        model.addAttribute("steps", approbationService.steps(id));
        Optional<Proforma> choisie = proformaService.getProformaChoisi(id);
        model.addAttribute("proformaChoisi", choisie.orElse(null));
        if (choisie.isPresent()) {
            model.addAttribute("detailsProforma", proformaService.details(choisie.get().getId()));
            model.addAttribute("totalChoisi", proformaService.total(choisie.get()));
        }
        try {
            model.addAttribute("offres", proformaService.suggererMeilleureOffre(id));
        } catch (RuntimeException e) {
            model.addAttribute("offres", new ArrayList<OffreScore>());
        }
        model.addAttribute("seuils", seuilRepo.findByActifTrueOrderByNiveauAsc());
        model.addAttribute("niveauxRequis", approbationService.niveauxRequis(da.getMontant()));
    }

    @GetMapping("/da/{id}/approbation")
    public String approbationForm(@PathVariable Integer id,
                                  @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                                  Model model, RedirectAttributes ra) {
        if (!acces.peutApprouver(user)) {
            ra.addFlashAttribute("error", "Seule la Direction Générale peut approuver ou rejeter une demande d'achat.");
            return "redirect:/da/" + id;
        }
        populateApprobationModel(model, id);
        return "da-approbation";
    }

    @PostMapping("/da/{id}/approbation")
    public String approbation(@PathVariable Integer id,
                              @RequestParam String decision,
                              @RequestParam(required = false) String motif,
                              @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                              Model model, RedirectAttributes ra) {
        if (!acces.peutApprouver(user)) {
            ra.addFlashAttribute("error", "Seule la Direction Générale peut approuver ou rejeter une demande d'achat.");
            return "redirect:/da/" + id;
        }
        boolean approuvee = "approuvee".equalsIgnoreCase(decision);
        try {
            daService.approuver(id, user, approuvee, motif);
            ra.addFlashAttribute("success", approuvee ? "DA approuvée par la Direction Générale."
                    : "DA rejetée par la Direction Générale.");
            return "redirect:/da/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateApprobationModel(model, id);
            return "da-approbation";
        }
    }
}
