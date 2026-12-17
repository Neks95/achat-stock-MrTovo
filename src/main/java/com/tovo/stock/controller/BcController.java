package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.BonCommandeService;
import com.tovo.stock.service.DemandeAchatService;
import com.tovo.stock.service.LookupService;
import com.tovo.stock.service.ProformaService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Controller
public class BcController {

    private final BonCommandeService bcService;
    private final DemandeAchatService daService;
    private final ProformaService proformaService;
    private final LookupService lookup;
    private final BonDeCommandeStatutRepository statutRepo;
    private final FournisseurRepository fournisseurRepo;
    private final DemandeAchatRepository daRepo;
    private final HistoriqueStatutDaRepository histRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeReceptionRepository brRepo;
    private final AccesService acces;

    public BcController(BonCommandeService bcService, DemandeAchatService daService,
                        ProformaService proformaService, LookupService lookup,
                        BonDeCommandeStatutRepository statutRepo, FournisseurRepository fournisseurRepo,
                        DemandeAchatRepository daRepo, HistoriqueStatutDaRepository histRepo,
                        BonDeCommandeRepository bcRepo, BonDeLivraisonRepository blRepo,
                        BonDeReceptionRepository brRepo, AccesService acces) {
        this.bcService = bcService;
        this.daService = daService;
        this.proformaService = proformaService;
        this.lookup = lookup;
        this.statutRepo = statutRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.daRepo = daRepo;
        this.histRepo = histRepo;
        this.bcRepo = bcRepo;
        this.blRepo = blRepo;
        this.brRepo = brRepo;
        this.acces = acces;
    }

    @GetMapping("/bc")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer statutId,
                       @RequestParam(required = false) Integer fournisseurId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutVoirBc(user)) {
            ra.addFlashAttribute("error", "La consultation des bons de commande est réservée aux services achat, finance, magasinage et à la direction.");
            return "redirect:/";
        }
        Page<BonDeCommande> resultats = bcService.rechercher(q, statutId, fournisseurId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("statuts", statutRepo.findAll());
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        model.addAttribute("q", q);
        model.addAttribute("statutId", statutId);
        model.addAttribute("fournisseurId", fournisseurId);
        model.addAttribute("size", size);
        return "bc-list";
    }

    private List<DemandeAchat> dasEligiblesBC() {
        List<DemandeAchat> das = new ArrayList<>();
        for (DemandeAchat da : daRepo.findAll()) {
            String st = histRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(da.getId())
                    .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
            if (!"approuvee".equals(st)) continue;
            Optional<Proforma> choisi = proformaService.getProformaChoisi(da.getId());
            if (choisi.isEmpty()) continue;
            if (bcRepo.findByIdProforma(choisi.get().getId()).isPresent()) continue;
            das.add(da);
        }
        das.sort((a, b) -> b.getId().compareTo(a.getId()));
        return das;
    }

    private void populateFormModel(Model model, Integer daId) {
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        model.addAttribute("dasEligibles", dasEligiblesBC());
        if (daId != null) {
            model.addAttribute("da", daRepo.findById(daId).orElse(null));
            Optional<Proforma> choisi = proformaService.getProformaChoisi(daId);
            model.addAttribute("proformaChoisi", choisi.orElse(null));
            if (choisi.isPresent()) {
                model.addAttribute("detailsProforma", proformaService.details(choisi.get().getId()));
                model.addAttribute("totalProforma", proformaService.total(choisi.get()));
                model.addAttribute("fournisseurChoisi", lookup.fournisseur(choisi.get().getIdFournisseur()));
            }
        }
    }

    @GetMapping("/bc/form")
    public String form(@RequestParam(required = false) Integer daId,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirBc(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut créer un bon de commande.");
            return "redirect:/bc";
        }
        if (daId == null) {
            populateFormModel(model, null);
            model.addAttribute("form", new Forms.BcForm());
            return "bc-form";
        }
        Optional<Proforma> choisi = proformaService.getProformaChoisi(daId);
        if (choisi.isEmpty()) {
            ra.addFlashAttribute("error", "Aucun proforma choisi pour cette demande d'achat.");
            return "redirect:/bc/form";
        }
        Proforma p = choisi.get();
        Forms.BcForm form = new Forms.BcForm();
        form.setIdDemandeAchat(daId);
        form.setIdProforma(p.getId());
        form.setIdFournisseur(p.getIdFournisseur());
        form.setDate(LocalDate.now());
        List<Forms.LignePrix> lignes = new ArrayList<>();
        for (ProformaDetail d : proformaService.details(p.getId())) {
            Forms.LignePrix l = new Forms.LignePrix();
            l.setIdArticle(d.getIdArticle());
            l.setQuantite(d.getQuantite());
            l.setPrix(d.getPrix());
            lignes.add(l);
        }
        form.setLignes(lignes);
        model.addAttribute("form", form);
        populateFormModel(model, daId);
        return "bc-form";
    }

    @PostMapping("/bc/create")
    public String create(@ModelAttribute("form") Forms.BcForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirBc(user)) {
            ra.addFlashAttribute("error", "Seul le service achat (ou la direction) peut créer un bon de commande.");
            return "redirect:/bc";
        }
        try {
            Integer id = bcService.createBC(form, user);
            ra.addFlashAttribute("success", "Bon de commande BC-" + String.format("%06d", id) + " créé.");
            return "redirect:/bc/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model, form.getIdDemandeAchat());
            return "bc-form";
        }
    }

    @GetMapping("/bc/{id}")
    public String fiche(@PathVariable Integer id,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        BonDeCommande bc = bcService.get(id);
        boolean roleGlobal = acces.peutVoirBc(user);
        if (!roleGlobal) {
            DemandeAchat daLiee = daService.get(bc.getIdDemandeAchat());
            if (!acces.peutVoirDa(user, daLiee)) {
                ra.addFlashAttribute("error", "Vous n'êtes pas autorisé à consulter ce bon de commande.");
                return "redirect:/";
            }
        }
        model.addAttribute("lectureSeule", !roleGlobal);
        model.addAttribute("bc", bc);
        model.addAttribute("details", bcService.details(id));
        model.addAttribute("total", lookup.totalBC(id));
        model.addAttribute("statutVal", lookup.valBcStatut(bc.getIdStatut()));
        model.addAttribute("da", daService.get(bc.getIdDemandeAchat()));
        model.addAttribute("fournisseur", lookup.fournisseur(bc.getIdFournisseur()));
        boolean peutVoirProforma = acces.peutVoirProformas(user);
        model.addAttribute("peutVoirProforma", peutVoirProforma);
        model.addAttribute("proforma", peutVoirProforma ? proformaService.get(bc.getIdProforma()) : null);
        model.addAttribute("bls", blRepo.findByIdBCOrderByDateDescIdDesc(id));
        model.addAttribute("brs", brRepo.findByIdBCOrderByDateDescIdDesc(id));
        return "bc-fiche";
    }
}
