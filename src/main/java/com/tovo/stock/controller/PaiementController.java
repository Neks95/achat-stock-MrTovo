package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.Facture;
import com.tovo.stock.entity.Paiement;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.FactureRepository;
import com.tovo.stock.repository.TypePaiementRepository;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.FactureService;
import com.tovo.stock.service.LookupService;
import com.tovo.stock.service.PaiementService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Controller
public class PaiementController {

    private final PaiementService paiementService;
    private final FactureService factureService;
    private final FactureRepository factureRepo;
    private final TypePaiementRepository typePaiementRepo;
    private final LookupService lookup;
    private final AccesService acces;

    public PaiementController(PaiementService paiementService, FactureService factureService,
                              FactureRepository factureRepo, TypePaiementRepository typePaiementRepo,
                              LookupService lookup, AccesService acces) {
        this.paiementService = paiementService;
        this.factureService = factureService;
        this.factureRepo = factureRepo;
        this.typePaiementRepo = typePaiementRepo;
        this.lookup = lookup;
        this.acces = acces;
    }

    @GetMapping("/paiement")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer factureId,
                       @RequestParam(required = false) Integer typeId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutVoirPaiements(user)) {
            ra.addFlashAttribute("error", "La consultation des paiements est réservée au service finance et à la direction.");
            return "redirect:/";
        }
        Page<Paiement> resultats = paiementService.rechercher(q, factureId, typeId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("factures", factureRepo.findAllByOrderByDateDescIdDesc());
        model.addAttribute("types", typePaiementRepo.findAll());
        model.addAttribute("q", q);
        model.addAttribute("factureId", factureId);
        model.addAttribute("typeId", typeId);
        model.addAttribute("size", size);
        return "paiement-list";
    }

    private void populateFormModel(Model model, Integer idFacture) {
        model.addAttribute("facturesPayables", paiementService.facturesPayables());
        model.addAttribute("types", typePaiementRepo.findAll());
        if (idFacture != null) {
            Facture f = factureRepo.findById(idFacture).orElse(null);
            model.addAttribute("facture", f);
            if (f != null) {
                model.addAttribute("totalPaye", paiementService.totalPaye(idFacture));
                model.addAttribute("resteAPayer", f.getMontantTTC().subtract(paiementService.totalPaye(idFacture)));
            }
        }
    }

    @GetMapping("/paiement/form")
    public String form(@RequestParam(required = false) Integer idFacture,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirPaiement(user)) {
            ra.addFlashAttribute("error", "Seul le service finance (ou la direction) peut enregistrer un paiement.");
            return "redirect:/paiement";
        }
        Forms.PaiementForm form = new Forms.PaiementForm();
        form.setDate(LocalDate.now());
        if (idFacture != null) {
            Facture f = factureRepo.findById(idFacture).orElse(null);
            if (f == null || !Boolean.TRUE.equals(f.getValideeFinance())
                    || "payee".equals(lookup.valFactureStatut(f.getIdStatut()))
                    || "bloquee".equals(lookup.valFactureStatut(f.getIdStatut()))) {
                ra.addFlashAttribute("error", "Cette facture n'est pas payable (non validée, bloquée ou déjà payée).");
                return "redirect:/paiement/form";
            }
            BigDecimal reste = f.getMontantTTC().subtract(paiementService.totalPaye(idFacture));
            form.setIdFacture(idFacture);
            form.setMontant(reste);
        }
        model.addAttribute("form", form);
        populateFormModel(model, idFacture);
        return "paiement-form";
    }

    @PostMapping("/paiement/create")
    public String create(@ModelAttribute("form") Forms.PaiementForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirPaiement(user)) {
            ra.addFlashAttribute("error", "Seul le service finance (ou la direction) peut enregistrer un paiement.");
            return "redirect:/paiement";
        }
        try {
            Integer id = paiementService.createPaiement(form, user);
            ra.addFlashAttribute("success", "Paiement PAY-" + String.format("%06d", id) + " enregistré.");
            return "redirect:/paiement/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model, form.getIdFacture());
            return "paiement-form";
        }
    }

    @GetMapping("/paiement/{id}")
    public String fiche(@PathVariable Integer id,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        if (!acces.peutVoirPaiements(user)) {
            ra.addFlashAttribute("error", "La consultation des paiements est réservée au service finance et à la direction.");
            return "redirect:/";
        }
        Paiement p = paiementService.get(id);
        Facture f = factureRepo.findById(p.getIdFacture()).orElseThrow();
        model.addAttribute("paiement", p);
        model.addAttribute("facture", f);
        model.addAttribute("totalPaye", paiementService.totalPaye(f.getId()));
        model.addAttribute("resteAPayer", f.getMontantTTC().subtract(paiementService.totalPaye(f.getId())));
        model.addAttribute("statutFacture", lookup.valFactureStatut(f.getIdStatut()));
        return "paiement-fiche";
    }
}
