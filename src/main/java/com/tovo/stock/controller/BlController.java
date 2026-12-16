package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.BonDeCommande;
import com.tovo.stock.entity.BonDeCommandeDetail;
import com.tovo.stock.entity.BonDeLivraison;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.BonDeCommandeRepository;
import com.tovo.stock.repository.BonDeLivraisonRepository;
import com.tovo.stock.repository.BonDeReceptionRepository;
import com.tovo.stock.service.BonCommandeService;
import com.tovo.stock.service.BonLivraisonService;
import com.tovo.stock.service.LookupService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;

@Controller
public class BlController {

    private final BonLivraisonService blService;
    private final BonCommandeService bcService;
    private final LookupService lookup;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeReceptionRepository brRepo;

    public BlController(BonLivraisonService blService, BonCommandeService bcService, LookupService lookup,
                        BonDeCommandeRepository bcRepo, BonDeLivraisonRepository blRepo,
                        BonDeReceptionRepository brRepo) {
        this.blService = blService;
        this.bcService = bcService;
        this.lookup = lookup;
        this.bcRepo = bcRepo;
        this.blRepo = blRepo;
        this.brRepo = brRepo;
    }

    @GetMapping("/bl")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer bcId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        Page<BonDeLivraison> resultats = blService.rechercher(q, bcId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("bcs", bcRepo.findAll());
        model.addAttribute("q", q);
        model.addAttribute("bcId", bcId);
        model.addAttribute("size", size);
        return "bl-list";
    }

    private void populateFormModel(Model model, Integer bcId) {
        List<BonDeCommande> eligibles = new ArrayList<>();
        for (BonDeCommande b : bcRepo.findAll()) {
            if (!"solde".equals(lookup.valBcStatut(b.getIdStatut()))) eligibles.add(b);
        }
        eligibles.sort((a, b) -> b.getId().compareTo(a.getId()));
        model.addAttribute("bcsEligibles", eligibles);
        if (bcId != null) {
            BonDeCommande bc = bcRepo.findById(bcId).orElse(null);
            model.addAttribute("bc", bc);
            if (bc != null) {
                List<BonDeCommandeDetail> detailsBC = bcService.details(bcId);
                model.addAttribute("detailsBC", detailsBC);
                Map<Integer, Integer> restes = new LinkedHashMap<>();
                for (BonDeCommandeDetail d : detailsBC) {
                    restes.put(d.getIdArticle(), blService.resteALivrer(bcId, d.getIdArticle()));
                }
                model.addAttribute("restes", restes);
            }
        }
    }

    @GetMapping("/bl/form")
    public String form(@RequestParam(required = false) Integer bcId, Model model) {
        Forms.BlForm form = new Forms.BlForm();
        form.setDate(LocalDate.now());
        if (bcId != null) {
            form.setIdBC(bcId);
            List<Forms.LigneQte> lignes = new ArrayList<>();
            for (BonDeCommandeDetail d : bcService.details(bcId)) {
                int reste = blService.resteALivrer(bcId, d.getIdArticle());
                if (reste > 0) {
                    Forms.LigneQte l = new Forms.LigneQte();
                    l.setIdArticle(d.getIdArticle());
                    l.setQuantite(reste);
                    lignes.add(l);
                }
            }
            form.setLignes(lignes);
        }
        model.addAttribute("form", form);
        populateFormModel(model, bcId);
        return "bl-form";
    }

    @PostMapping("/bl/create")
    public String create(@ModelAttribute("form") Forms.BlForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        try {
            Integer id = blService.createBL(form, user);
            ra.addFlashAttribute("success", "Bon de livraison BL-" + String.format("%06d", id) + " créé.");
            return "redirect:/bl/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model, form.getIdBC());
            return "bl-form";
        }
    }

    @GetMapping("/bl/{id}")
    public String fiche(@PathVariable Integer id, Model model) {
        BonDeLivraison bl = blService.get(id);
        model.addAttribute("bl", bl);
        model.addAttribute("details", blService.details(id));
        model.addAttribute("bc", bcService.get(bl.getIdBC()));
        model.addAttribute("statutBc", bcService.statutVal(bl.getIdBC()));
        model.addAttribute("brs", brRepo.findByIdBLOrderByDateDescIdDesc(id));
        return "bl-fiche";
    }
}
