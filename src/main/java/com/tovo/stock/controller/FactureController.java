package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.*;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Controller
public class FactureController {

    private final FactureService factureService;
    private final PaiementService paiementService;
    private final BonReceptionService brService;
    private final BonCommandeService bcService;
    private final LookupService lookup;
    private final FactureStatutRepository statutRepo;
    private final FournisseurRepository fournisseurRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeCommandeRepository bcRepo;

    public FactureController(FactureService factureService, PaiementService paiementService,
                             BonReceptionService brService, BonCommandeService bcService,
                             LookupService lookup, FactureStatutRepository statutRepo,
                             FournisseurRepository fournisseurRepo, BonDeReceptionRepository brRepo,
                             BonDeCommandeRepository bcRepo) {
        this.factureService = factureService;
        this.paiementService = paiementService;
        this.brService = brService;
        this.bcService = bcService;
        this.lookup = lookup;
        this.statutRepo = statutRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.brRepo = brRepo;
        this.bcRepo = bcRepo;
    }

    @GetMapping("/facture")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer statutId,
                       @RequestParam(required = false) Integer fournisseurId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        Page<Facture> resultats = factureService.rechercher(q, statutId, fournisseurId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("statuts", statutRepo.findAll());
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        model.addAttribute("q", q);
        model.addAttribute("statutId", statutId);
        model.addAttribute("fournisseurId", fournisseurId);
        model.addAttribute("size", size);
        return "facture-list";
    }

    private void populateFormModel(Model model, Integer idBR) {
        model.addAttribute("brsFacturables", factureService.brsFacturables());
        model.addAttribute("tauxTva", factureService.tauxTva());
        if (idBR != null) {
            BonDeReception br = brRepo.findById(idBR).orElse(null);
            model.addAttribute("br", br);
            if (br != null) {
                BonDeCommande bc = bcRepo.findById(br.getIdBC()).orElse(null);
                model.addAttribute("bc", bc);
                if (bc != null) {
                    model.addAttribute("fournisseur", lookup.fournisseur(bc.getIdFournisseur()));
                }
                List<BonDeReceptionDetail> detailsBR = brService.details(idBR);
                model.addAttribute("detailsBR", detailsBR);
                java.util.Map<Integer, Integer> facturableMap = new java.util.LinkedHashMap<>();
                java.util.Map<Integer, Integer> dejaFactureMap = new java.util.LinkedHashMap<>();
                java.util.Map<Integer, BigDecimal> prixBCMap = new java.util.LinkedHashMap<>();
                java.util.Map<Integer, Integer> qteBCMap = new java.util.LinkedHashMap<>();
                if (bc != null) {
                    for (BonDeCommandeDetail cd : bcService.details(bc.getId())) {
                        qteBCMap.put(cd.getIdArticle(), cd.getQuantite());
                    }
                }
                for (BonDeReceptionDetail d : detailsBR) {
                    facturableMap.put(d.getIdArticle(), factureService.facturableRestante(d));
                    dejaFactureMap.put(d.getIdArticle(), factureService.quantiteDejaFacturee(d.getIdBR(), d.getIdArticle()));
                    prixBCMap.put(d.getIdArticle(), factureService.prixBC(idBR, d.getIdArticle()));
                }
                model.addAttribute("qteBCMap", qteBCMap);
                model.addAttribute("facturableMap", facturableMap);
                model.addAttribute("dejaFactureMap", dejaFactureMap);
                model.addAttribute("prixBCMap", prixBCMap);
            }
        }
    }

    @GetMapping("/facture/form")
    public String form(@RequestParam(required = false) Integer idBR, Model model, RedirectAttributes ra) {
        Forms.FactureForm form = new Forms.FactureForm();
        form.setDate(LocalDate.now());
        if (idBR != null) {
            BonDeReception br = brRepo.findById(idBR).orElse(null);
            if (br == null) {
                ra.addFlashAttribute("error", "Bon de réception introuvable.");
                return "redirect:/facture/form";
            }
            form.setIdBR(idBR);
            List<Forms.LigneFacture> lignes = new ArrayList<>();
            for (BonDeReceptionDetail d : brService.details(idBR)) {
                int restante = factureService.facturableRestante(d);
                if (restante > 0) {
                    Forms.LigneFacture l = new Forms.LigneFacture();
                    l.setIdArticle(d.getIdArticle());
                    l.setQuantite(restante);
                    l.setPrixUnitaire(factureService.prixBC(idBR, d.getIdArticle()));
                    lignes.add(l);
                }
            }
            if (lignes.isEmpty()) {
                ra.addFlashAttribute("error", "Toutes les quantités facturables de ce bon de réception sont déjà facturées ou retournées.");
                return "redirect:/facture/form";
            }
            form.setLignes(lignes);
        }
        model.addAttribute("form", form);
        populateFormModel(model, idBR);
        return "facture-form";
    }

    @PostMapping("/facture/create")
    public String create(@ModelAttribute("form") Forms.FactureForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        try {
            Integer id = factureService.createFacture(form, user);
            Facture f = factureService.get(id);
            if ("bloquee".equals(lookup.valFactureStatut(f.getIdStatut()))) {
                ra.addFlashAttribute("warning", "Facture " + f.getNumero()
                        + " créée mais BLOQUÉE : écart détecté lors du rapprochement à trois pièces (BC / réception acceptée / facture).");
            } else {
                ra.addFlashAttribute("success", "Facture " + f.getNumero()
                        + " créée et validée (rapprochement à trois pièces conforme). En attente de règlement.");
            }
            return "redirect:/facture/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model, form.getIdBR());
            return "facture-form";
        }
    }

    @GetMapping("/facture/{id}")
    public String fiche(@PathVariable Integer id, Model model) {
        Facture f = factureService.get(id);
        BonDeReception br = brRepo.findById(f.getIdBR()).orElse(null);
        BonDeCommande bc = br == null ? null : bcRepo.findById(br.getIdBC()).orElse(null);
        BigDecimal totalPaye = paiementService.totalPaye(id);
        java.util.Map<Integer, Integer> accepteMap = new java.util.LinkedHashMap<>();
        java.util.Map<Integer, BigDecimal> prixBCMap = new java.util.LinkedHashMap<>();
        java.util.Map<Integer, Integer> qteBCMap = new java.util.LinkedHashMap<>();
        if (br != null) {
            for (BonDeReceptionDetail d : brService.details(br.getId())) {
                accepteMap.put(d.getIdArticle(), factureService.quantiteFacturable(d));
                prixBCMap.put(d.getIdArticle(), factureService.prixBC(br.getId(), d.getIdArticle()));
            }
            if (bc != null) {
                for (BonDeCommandeDetail d : bcService.details(bc.getId())) {
                    qteBCMap.put(d.getIdArticle(), d.getQuantite());
                }
            }
        }
        model.addAttribute("facture", f);
        model.addAttribute("details", factureService.details(id));
        model.addAttribute("accepteMap", accepteMap);
        model.addAttribute("prixBCMap", prixBCMap);
        model.addAttribute("qteBCMap", qteBCMap);
        model.addAttribute("paiements", factureService.paiements(id));
        model.addAttribute("totalPaye", totalPaye);
        model.addAttribute("resteAPayer", f.getMontantTTC().subtract(totalPaye));
        model.addAttribute("br", br);
        model.addAttribute("bc", bc);
        model.addAttribute("fournisseur", bc == null ? null : lookup.fournisseur(bc.getIdFournisseur()));
        model.addAttribute("statutVal", lookup.valFactureStatut(f.getIdStatut()));
        return "facture-fiche";
    }

    @PostMapping("/facture/{id}/autoriser")
    public String autoriser(@PathVariable Integer id,
                            @RequestParam(required = false) String motif,
                            @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                            RedirectAttributes ra) {
        try {
            factureService.autoriserException(id, user, motif);
            ra.addFlashAttribute("success", "Exception autorisée et motivée : la facture est validée et peut être payée.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/facture/" + id;
    }
}
