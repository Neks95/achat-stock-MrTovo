package com.tovo.stock;

import com.tovo.stock.controller.FinanceController;
import com.tovo.stock.dto.FinanceDashboard;
import com.tovo.stock.entity.BudgetDepartement;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.BudgetDepartementRepository;
import com.tovo.stock.repository.RoleRepository;
import com.tovo.stock.service.FinanceDashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FinanceDashboardTests {

    @Autowired FinanceDashboardService financeService;
    @Autowired FinanceController financeController;
    @Autowired BudgetDepartementRepository budgetRepo;
    @Autowired RoleRepository roleRepo;

    private static void assertAr(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "Attendu " + expected + " mais obtenu " + actual);
    }

    private Utilisateur userWithRole(String roleVal) {
        Utilisateur u = new Utilisateur();
        u.setIdRole(roleRepo.findByVal(roleVal).orElseThrow().getId());
        return u;
    }

    @Test
    void indicateursAnnuelsCalculesDepuisLesDonneesReelles() {
        FinanceDashboard d = financeService.buildDashboard("annee", null, null, "annee", null, null, null);

        assertAr("31620000", d.getTotalEngagements());
        assertAr("34104000", d.getTotalAchats());
        assertAr("0", d.getTotalAvoirs());
        assertAr("34104000", d.getTotalDepenses());
        assertAr("21140000", d.getTotalPaiements());
        assertAr("12964000", d.getPaiementsEnAttente());
        assertEquals(3, d.getNbFactures());
        assertEquals("2026", d.getEvolutionLabels().get(0));
        assertNotNull(d.getChartJson());
        assertTrue(d.getChartJson().contains("\"evolution\""));
    }

    @Test
    void evolutionMensuelleEtFiltreParTypeOperation() {
        FinanceDashboard d = financeService.buildDashboard("annee", null, null, "mois", null, null, null);
        assertTrue(d.getEvolutionLabels().contains("2026-11"));
        assertTrue(d.getEvolutionLabels().contains("2026-12"));
        int iNov = d.getEvolutionLabels().indexOf("2026-11");
        int iDec = d.getEvolutionLabels().indexOf("2026-12");
        assertAr("31620000", d.getEvolutionSeries().get("ENGAGEMENT").get(iNov));
        assertAr("34104000", d.getEvolutionSeries().get("FACTURE").get(iNov));
        assertAr("0", d.getEvolutionSeries().get("PAIEMENT").get(iNov));
        assertAr("21140000", d.getEvolutionSeries().get("PAIEMENT").get(iDec));

        FinanceDashboard paiements = financeService.buildDashboard("annee", null, null, "mois", null, null, "PAIEMENT");
        assertEquals(3, paiements.getNbOperations());
        assertTrue(paiements.getOperations().stream().allMatch(o -> "PAIEMENT".equals(o.getType())));
    }

    @Test
    void filtresParDepartementEtParFournisseur() {
        FinanceDashboard dept4 = financeService.buildDashboard("annee", null, null, "mois", 4, null, null);
        assertAr("25000000", dept4.getTotalEngagements());
        assertAr("30000000", dept4.getTotalAchats());
        assertAr("30000000", dept4.getTotalDepenses());
        assertAr("21140000", dept4.getTotalPaiements());
        assertAr("8860000", dept4.getPaiementsEnAttente());
        assertEquals(1, dept4.getDepartements().size());
        assertEquals(4, dept4.getDepartements().get(0).getIdDepartement());
        FinanceDashboard.DepartementStat st4 = dept4.getDepartements().get(0);
        assertAr("45000000", st4.getBudget());
        assertAr("15000000", st4.getEcart());
        assertEquals(66.67, st4.getPourcentage(), 0.01);
        assertEquals("OK", st4.getAlerte());

        FinanceDashboard fourn2 = financeService.buildDashboard("annee", null, null, "mois", null, 2, null);
        assertAr("30000000", fourn2.getTotalAchats());
        assertEquals(1, fourn2.getFournisseurs().size());
        FinanceDashboard.FournisseurStat f2 = fourn2.getFournisseurs().get(0);
        assertEquals("TechnoStore Mada", f2.getFournisseur());
        assertAr("28200000", f2.getEngage());
        assertAr("30000000", f2.getFacture());
        assertAr("21140000", f2.getPaye());
        assertAr("8860000", f2.getReste());
    }

    @Test
    void periodePersonnaliseeIsoleLesOperationsDeNovembre() {
        FinanceDashboard d = financeService.buildDashboard("personnalise",
                java.time.LocalDate.of(2026, 11, 1), java.time.LocalDate.of(2026, 11, 30),
                "jour", null, null, null);
        assertAr("31620000", d.getTotalEngagements());
        assertAr("34104000", d.getTotalAchats());
        assertAr("0", d.getTotalPaiements());
        assertAr("12964000", d.getPaiementsEnAttente());
        assertEquals(6, d.getNbOperations());
    }

    @Test
    void alerteDepassementBudgetaire() {
        BudgetDepartement budget = budgetRepo.findByIdDepartementAndAnnee(4, 2026).orElseThrow();
        budget.setMontantPrevisionnel(new BigDecimal("20000000"));
        budgetRepo.saveAndFlush(budget);

        FinanceDashboard d = financeService.buildDashboard("annee", null, null, "mois", 4, null, null);
        FinanceDashboard.DepartementStat st = d.getDepartements().get(0);
        assertAr("-10000000", st.getEcart());
        assertEquals(150.0, st.getPourcentage(), 0.01);
        assertEquals("Dépassement", st.getAlerte());
    }

    @Test
    void accesReserveDirectionEtFinance() {
        ExtendedModelMap model = new ExtendedModelMap();
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();

        String vueFinance = financeController.dashboard("annee", null, null, "mois", null, null, null,
                userWithRole("finance"), model, ra);
        assertEquals("finance-dashboard", vueFinance);
        assertTrue(model.containsAttribute("dashboard"));
        assertFalse(model.containsAttribute("error"));

        ExtendedModelMap modelDir = new ExtendedModelMap();
        String vueDirection = financeController.dashboard("annee", null, null, "mois", null, null, null,
                userWithRole("direction"), modelDir, new RedirectAttributesModelMap());
        assertEquals("finance-dashboard", vueDirection);

        ExtendedModelMap modelAchat = new ExtendedModelMap();
        RedirectAttributesModelMap raAchat = new RedirectAttributesModelMap();
        String vueRefusee = financeController.dashboard("annee", null, null, "mois", null, null, null,
                userWithRole("achat"), modelAchat, raAchat);
        assertEquals("redirect:/", vueRefusee);
        assertTrue(raAchat.getFlashAttributes().containsKey("error"));
        assertFalse(modelAchat.containsAttribute("dashboard"));

        assertFalse(financeController.peutConsulter("employee"));
        assertTrue(financeController.peutConsulter("direction"));
        assertTrue(financeController.peutConsulter("finance"));
    }
}
