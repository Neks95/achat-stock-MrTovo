package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.DemandeAchatService;
import com.tovo.stock.service.LookupService;
import com.tovo.stock.service.ProformaService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
public class ProformaController {

    private final ProformaService proformaService;
    private final DemandeAchatService daService;
    private final ProformaStatutRepository statutRepo;
    private final FournisseurRepository fournisseurRepo;
    private final DemandeAchatRepository daRepo;
    private final DemandeAchatDetailRepository daDetailRepo;
    private final ArticleRepository articleRepo;
    private final LookupService lookup;
    private final AccesService acces;

    public ProformaController(ProformaService proformaService, DemandeAchatService daService,
                              ProformaStatutRepository statutRepo, FournisseurRepository fournisseurRepo,
                              DemandeAchatRepository daRepo, DemandeAchatDetailRepository daDetailRepo,
                              ArticleRepository articleRepo, LookupService lookup, AccesService acces) {
        this.proformaService = proformaService;
        this.daService = daService;
        this.statutRepo = statutRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.daRepo = daRepo;
        this.daDetailRepo = daDetailRepo;
        this.articleRepo = articleRepo;
        this.lookup = lookup;
        this.acces = acces;
    }

    @GetMapping("/proforma")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer statutId,
                       @RequestParam(required = false) Integer daId,
                       @RequestParam(required = false) Integer fournisseurId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutVoirProformas(user)) {
            ra.addFlashAttribute("error", "La consultation des proformas est réservée au service achat et à la direction.");
            return "redirect:/";
        }
        Page<Proforma> resultats = proformaService.rechercher(q, statutId, daId, fournisseurId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("statuts", statutRepo.findAll());
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        List<DemandeAchat> das = new ArrayList<>(daRepo.findAll());
        das.sort((a, b) -> b.getId().compareTo(a.getId()));
        model.addAttribute("demandes", das);
        model.addAttribute("q", q);
        model.addAttribute("statutId", statutId);
        model.addAttribute("daId", daId);
        model.addAttribute("fournisseurId", fournisseurId);
        model.addAttribute("size", size);
        return "da-proforma-list";
    }

    private void populateFormModel(Model model, Integer idDa) {
        model.addAttribute("da", daService.get(idDa));
        model.addAttribute("priorite", daService.getPriorite(idDa));
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        model.addAttribute("statutVal", daService.statutVal(idDa));
    }

    @GetMapping("/da/{id}/proforma-form")
    public String form(@PathVariable Integer id,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirProforma(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut saisir un proforma.");
            return "redirect:/da/" + id;
        }
        DemandeAchat da = daService.get(id);
        Forms.ProformaForm form = new Forms.ProformaForm();
        form.setIdDemandeAchat(id);
        List<Forms.LigneProforma> lignes = new ArrayList<>();
        for (DemandeAchatDetail d : daDetailRepo.findByIdDemandeAchat(id)) {
            int reliquat = d.getQuantite() - d.getQuantiteLivree();
            if (reliquat > 0) {
                Forms.LigneProforma l = new Forms.LigneProforma();
                l.setIdArticle(d.getIdArticle());
                l.setQuantite(reliquat);
                lignes.add(l);
            }
        }
        form.setLignes(lignes);
        model.addAttribute("form", form);
        populateFormModel(model, id);
        return "da-proforma-form";
    }

    @PostMapping("/proforma/create")
    public String create(@ModelAttribute("form") Forms.ProformaForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirProforma(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut saisir un proforma.");
            return "redirect:/";
        }
        try {
            Integer id = proformaService.createProforma(form, user);
            ra.addFlashAttribute("success", "Proforma PF-" + String.format("%06d", id) + " enregistré.");
            return "redirect:/proforma/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            if (form.getIdDemandeAchat() != null) populateFormModel(model, form.getIdDemandeAchat());
            else {
                model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
            }
            return "da-proforma-form";
        }
    }

    @GetMapping("/proforma/{id}")
    public String fiche(@PathVariable Integer id,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        if (!acces.peutVoirProformas(user)) {
            ra.addFlashAttribute("error", "La consultation des proformas est réservée au service achat et à la direction.");
            return "redirect:/";
        }
        Proforma p = proformaService.get(id);
        model.addAttribute("proforma", p);
        model.addAttribute("details", proformaService.details(id));
        model.addAttribute("total", proformaService.total(p));
        model.addAttribute("da", daService.get(p.getIdDemandeAchat()));
        model.addAttribute("fournisseur", lookup.fournisseur(p.getIdFournisseur()));
        model.addAttribute("statutVal", lookup.valProformaStatut(p.getIdStatut()));
        model.addAttribute("statutDa", proformaService.statutDa(p.getIdDemandeAchat()));
        return "da-proforma-fiche";
    }
}
