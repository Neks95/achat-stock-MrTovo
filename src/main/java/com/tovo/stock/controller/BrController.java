package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.BonCommandeService;
import com.tovo.stock.service.BonLivraisonService;
import com.tovo.stock.service.BonReceptionService;
import com.tovo.stock.service.DemandeAchatService;
import com.tovo.stock.service.LookupService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;

@Controller
public class BrController {

    private final BonReceptionService brService;
    private final BonLivraisonService blService;
    private final BonCommandeService bcService;
    private final com.tovo.stock.repository.BonDeCommandeRepository bcRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final LookupService lookup;
    private final AccesService acces;
    private final DemandeAchatService daService;

    public BrController(BonReceptionService brService, BonLivraisonService blService,
                        BonCommandeService bcService, com.tovo.stock.repository.BonDeCommandeRepository bcRepo,
                        BonDeLivraisonRepository blRepo, BonDeCommandeDetailRepository bcDetailRepo,
                        LookupService lookup, AccesService acces, DemandeAchatService daService) {
        this.brService = brService;
        this.blService = blService;
        this.bcService = bcService;
        this.bcRepo = bcRepo;
        this.blRepo = blRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.lookup = lookup;
        this.acces = acces;
        this.daService = daService;
    }

    @GetMapping("/br")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Integer bcId,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutVoirBr(user)) {
            ra.addFlashAttribute("error", "La consultation des bons de réception est réservée aux services achat, finance, magasinage et à la direction.");
            return "redirect:/";
        }
        Page<BonDeReception> resultats = brService.rechercher(q, bcId, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("bcs", bcRepo.findAll());
        model.addAttribute("q", q);
        model.addAttribute("bcId", bcId);
        model.addAttribute("size", size);
        return "br-list";
    }

    private void populateFormModel(Model model, Integer blId) {
        List<BonDeLivraison> bls = brService.bonsDeLivraisonSansReception();
        model.addAttribute("blsSansReception", bls);
        if (blId != null) {
            BonDeLivraison bl = blRepo.findById(blId).orElse(null);
            model.addAttribute("bl", bl);
            if (bl != null) {
                BonDeCommande bc = bcRepo.findById(bl.getIdBC()).orElse(null);
                model.addAttribute("bc", bc);
                List<BonDeLivraisonDetail> blDetails = blService.details(blId);
                model.addAttribute("blDetails", blDetails);
                Map<Integer, Integer> qteBC = new LinkedHashMap<>();
                Map<Integer, Integer> prixBC = new LinkedHashMap<>();
                if (bc != null) {
                    for (BonDeCommandeDetail d : bcDetailRepo.findByIdBC(bc.getId())) {
                        qteBC.put(d.getIdArticle(), d.getQuantite());
                        prixBC.put(d.getIdArticle(), d.getPrix().intValue());
                    }
                }
                model.addAttribute("qteBC", qteBC);
                model.addAttribute("restesBC", qteBC);
            }
        }
    }

    @GetMapping("/br/form")
    public String form(@RequestParam(required = false) Integer blId,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirBr(user)) {
            ra.addFlashAttribute("error", "Seuls le magasinier, le service achat ou la direction peuvent saisir une réception.");
            return "redirect:/br";
        }
        Forms.BrForm form = new Forms.BrForm();
        form.setDate(LocalDate.now());
        if (blId != null) {
            BonDeLivraison bl = blRepo.findById(blId).orElse(null);
            if (bl != null) {
                form.setIdBC(bl.getIdBC());
                form.setIdBL(bl.getId());
                List<Forms.LigneBr> lignes = new ArrayList<>();
                for (BonDeLivraisonDetail d : blService.details(blId)) {
                    Forms.LigneBr l = new Forms.LigneBr();
                    l.setIdArticle(d.getIdArticle());
                    l.setQuantiteRecue(d.getQuantite());
                    l.setQuantiteAcceptee(d.getQuantite());
                    lignes.add(l);
                }
                form.setLignes(lignes);
            }
        }
        model.addAttribute("form", form);
        populateFormModel(model, blId);
        return "br-form";
    }

    @PostMapping("/br/create")
    public String create(@ModelAttribute("form") Forms.BrForm form,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         Model model, RedirectAttributes ra) {
        if (!acces.peutSaisirBr(user)) {
            ra.addFlashAttribute("error", "Seuls le magasinier, le service achat ou la direction peuvent saisir une réception.");
            return "redirect:/br";
        }
        try {
            Integer id = brService.createBR(form, user);
            ra.addFlashAttribute("success", "Bon de réception BR-" + String.format("%06d", id)
                    + " enregistré : les quantités acceptées sont entrées en stock disponible.");
            return "redirect:/br/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("error", e.getMessage());
            populateFormModel(model, form.getIdBL());
            return "br-form";
        }
    }

    @GetMapping("/br/{id}")
    public String fiche(@PathVariable Integer id,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        BonDeReception br = brService.get(id);
        boolean roleGlobal = acces.peutVoirBr(user);
        if (!roleGlobal) {
            BonDeCommande bcLie = bcService.get(br.getIdBC());
            if (!acces.peutVoirDa(user, daService.get(bcLie.getIdDemandeAchat()))) {
                ra.addFlashAttribute("error", "Vous n'êtes pas autorisé à consulter ce bon de réception.");
                return "redirect:/";
            }
        }
        model.addAttribute("lectureSeule", !roleGlobal);
        List<BonDeReceptionDetail> details = brService.details(id);
        Map<Integer, List<BonDeRetour>> retoursParDetail = new LinkedHashMap<>();
        Map<Integer, Integer> retourneParDetail = new LinkedHashMap<>();
        Map<Integer, Integer> restantParDetail = new LinkedHashMap<>();
        for (BonDeReceptionDetail d : details) {
            List<BonDeRetour> rs = brService.retours(d.getId());
            retoursParDetail.put(d.getId(), rs);
            int deja = rs.stream().mapToInt(BonDeRetour::getQuantite).sum();
            retourneParDetail.put(d.getId(), deja);
            restantParDetail.put(d.getId(), Math.max(0, d.getQuantite() - deja));
        }
        model.addAttribute("br", br);
        model.addAttribute("details", details);
        model.addAttribute("bc", bcService.get(br.getIdBC()));
        model.addAttribute("bl", blService.get(br.getIdBL()));
        model.addAttribute("retoursParDetail", retoursParDetail);
        model.addAttribute("retourneParDetail", retourneParDetail);
        model.addAttribute("restantParDetail", restantParDetail);
        model.addAttribute("avoirs", brService.avoirsDeBr(id));
        return "br-fiche";
    }

    @PostMapping("/br/detail/{idDetail}/retour")
    public String retour(@PathVariable Integer idDetail,
                         @RequestParam Integer quantite,
                         @RequestParam(required = false) String motif,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                         RedirectAttributes ra) {
        if (!acces.peutSaisirBr(user)) {
            ra.addFlashAttribute("error", "Seuls le magasinier, le service achat ou la direction peuvent enregistrer un bon de retour.");
            return "redirect:/br";
        }
        BonDeReceptionDetail detail = null;
        try {
            detail = brService.getDetail(idDetail);
            Integer idRetour = brService.createBonDeRetour(idDetail, quantite, motif, date, user);
            ra.addFlashAttribute("success", "Bon de retour RT-" + String.format("%06d", idRetour)
                    + " enregistré : sortie de stock tracée.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        if (detail == null) return "redirect:/br";
        return "redirect:/br/" + detail.getIdBR() + "#detail-" + idDetail;
    }
}
