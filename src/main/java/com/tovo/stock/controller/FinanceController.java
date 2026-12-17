package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.FinanceDashboard;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.DepartementRepository;
import com.tovo.stock.repository.FournisseurRepository;
import com.tovo.stock.service.FinanceDashboardService;
import com.tovo.stock.service.LookupService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

/**
 * Tableau de bord financier dédié au Directeur Général et au service Finance.
 * Toutes les statistiques sont calculées à partir des données réelles (BC, factures, avoirs, paiements, budgets).
 */
@Controller
public class FinanceController {

    private static final List<String> ROLES_AUTORISES = List.of("direction", "finance");
    private static final List<String> PERIODES = List.of("annee", "semestre", "trimestre", "mois", "jour", "personnalise", "tout");
    private static final List<String> GRANULARITES = List.of("jour", "mois", "trimestre", "semestre", "annee");
    private static final List<String> TYPES = List.of("ENGAGEMENT", "FACTURE", "PAIEMENT", "AVOIR");

    private final FinanceDashboardService financeService;
    private final DepartementRepository departementRepo;
    private final FournisseurRepository fournisseurRepo;
    private final LookupService lookup;

    public FinanceController(FinanceDashboardService financeService, DepartementRepository departementRepo,
                             FournisseurRepository fournisseurRepo, LookupService lookup) {
        this.financeService = financeService;
        this.departementRepo = departementRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.lookup = lookup;
    }

    public boolean peutConsulter(String role) {
        return role != null && ROLES_AUTORISES.contains(role);
    }

    @GetMapping("/finance")
    public String dashboard(@RequestParam(required = false, defaultValue = "annee") String periode,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                            @RequestParam(required = false, defaultValue = "mois") String granularite,
                            @RequestParam(required = false) Integer idDepartement,
                            @RequestParam(required = false) Integer idFournisseur,
                            @RequestParam(required = false) String typeOperation,
                            @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                            Model model, RedirectAttributes ra) {
        String role = lookup.roleVal(user.getIdRole());
        if (!peutConsulter(role)) {
            ra.addFlashAttribute("error", "Le tableau de bord financier est réservé au Directeur Général et au service Finance.");
            return "redirect:/";
        }

        FinanceDashboard dashboard = financeService.buildDashboard(periode, dateDebut, dateFin, granularite,
                idDepartement, idFournisseur, typeOperation);

        model.addAttribute("dashboard", dashboard);
        model.addAttribute("departements", departementRepo.findAllByOrderByNomAsc());
        model.addAttribute("fournisseurs", fournisseurRepo.findAllByOrderByNomAsc());
        model.addAttribute("periodes", PERIODES);
        model.addAttribute("granularites", GRANULARITES);
        model.addAttribute("typesOperation", TYPES);
        model.addAttribute("periode", dashboard.getPeriode());
        model.addAttribute("granularite", dashboard.getGranularite());
        model.addAttribute("dateDebut", dashboard.getDateDebut());
        model.addAttribute("dateFin", dashboard.getDateFin());
        model.addAttribute("idDepartement", dashboard.getIdDepartement());
        model.addAttribute("idFournisseur", dashboard.getIdFournisseur());
        model.addAttribute("typeOperation", dashboard.getTypeOperation());
        return "finance-dashboard";
    }
}
