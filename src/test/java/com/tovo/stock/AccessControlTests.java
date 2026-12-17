package com.tovo.stock;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.controller.*;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.SuiviDemande;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Vérifie les restrictions de consultation et d'export selon les rôles réels
 * (employé, chef de département, magasinier, achat, finance, direction).
 */
@SpringBootTest
@Transactional
class AccessControlTests {

    @Autowired AccesService acces;
    @Autowired LookupService lookup;
    @Autowired UtilisateurRepository utilisateurRepo;
    @Autowired DemandeAchatService daService;
    @Autowired DemandeAchatRepository daRepo;
    @Autowired BonDeCommandeRepository bcRepo;
    @Autowired FactureRepository factureRepo;
    @Autowired HomeController homeController;
    @Autowired DaController daController;
    @Autowired BcController bcController;
    @Autowired BlController blController;
    @Autowired BrController brController;
    @Autowired FactureController factureController;
    @Autowired PaiementController paiementController;
    @Autowired ProformaController proformaController;
    @Autowired StockController stockController;
    @Autowired ValidationAchatController validationAchatController;
    @Autowired ExportController exportController;
    @Autowired SuiviController suiviController;
    @Autowired BonDeLivraisonRepository blRepo;
    @Autowired BonDeReceptionRepository brRepo;
    @Autowired NotificationController notificationController;
    @Autowired NotificationService notificationService;

    private Utilisateur u(int id) { return utilisateurRepo.findById(id).orElseThrow(); }
    private Utilisateur direction() { return u(1); }
    private Utilisateur achat() { return u(2); }
    private Utilisateur magasinier() { return u(3); }
    private Utilisateur finance() { return u(4); }
    private Utilisateur chefInfo() { return u(5); }
    private Utilisateur representantInfo() { return u(6); }
    private Utilisateur employeAchats() { return u(9); }

    private Forms.DaForm daForm(String justification) {
        Forms.DaForm f = new Forms.DaForm();
        f.setDateSouhaitee(java.time.LocalDate.now().plusDays(10));
        f.setIdCentreCout(1);
        f.setJustification(justification);
        Forms.LigneDa l = new Forms.LigneDa();
        l.setTypeLigne("CATALOGUE");
        l.setIdArticle(10);
        l.setQuantite(1);
        f.setLignes(List.of(l));
        return f;
    }

    @Test
    void matriceAccesParRole() {
        Utilisateur emp = employeAchats();
        Utilisateur chef = chefInfo();
        Utilisateur mag = magasinier();
        Utilisateur ach = achat();
        Utilisateur fin = finance();
        Utilisateur dir = direction();

        // Employé simple : crée et ne voit que ses propres DA, aucun document aval
        assertTrue(acces.peutCreerDa(emp));
        assertFalse(acces.peutVoirToutesDa(emp));
        assertFalse(acces.peutVoirProformas(emp));
        assertFalse(acces.peutVoirBc(emp));
        assertFalse(acces.peutVoirBl(emp));
        assertFalse(acces.peutVoirBr(emp));
        assertFalse(acces.peutVoirFactures(emp));
        assertFalse(acces.peutVoirPaiements(emp));
        assertFalse(acces.peutVoirStock(emp));

        // Chef de département : DA de son département uniquement, validation hiérarchique limitée
        assertFalse(acces.peutVoirToutesDa(chef));
        assertEquals(4, acces.departement(chef));
        assertFalse(acces.peutVoirFactures(chef));
        assertFalse(acces.peutVoirBc(chef));
        assertFalse(acces.peutVoirStock(chef));

        // Magasinier : DA/BC/BL/BR/stock, rien côté proformas/factures/paiements
        assertTrue(acces.peutVoirToutesDa(mag));
        assertTrue(acces.peutVoirBc(mag));
        assertTrue(acces.peutVoirBl(mag));
        assertTrue(acces.peutVoirBr(mag));
        assertTrue(acces.peutVoirStock(mag));
        assertFalse(acces.peutVoirProformas(mag));
        assertFalse(acces.peutVoirFactures(mag));
        assertFalse(acces.peutVoirPaiements(mag));

        // Achat : DA/proformas/BC/BL/BR/factures/stock, pas de paiements
        assertTrue(acces.peutVoirProformas(ach));
        assertTrue(acces.peutVoirFactures(ach));
        assertFalse(acces.peutVoirPaiements(ach));
        assertFalse(acces.peutSaisirPaiement(ach));

        // Finance : factures, paiements, BC/BL/BR/stock, pas de proformas ni de saisie BC
        assertTrue(acces.peutVoirFactures(fin));
        assertTrue(acces.peutVoirPaiements(fin));
        assertTrue(acces.peutVoirBc(fin));
        assertTrue(acces.peutVoirBr(fin));
        assertTrue(acces.peutVoirStock(fin));
        assertFalse(acces.peutVoirProformas(fin));
        assertFalse(acces.peutSaisirBc(fin));

        // Direction : tout
        assertTrue(acces.peutVoirProformas(dir));
        assertTrue(acces.peutVoirBc(dir));
        assertTrue(acces.peutVoirBl(dir));
        assertTrue(acces.peutVoirBr(dir));
        assertTrue(acces.peutVoirFactures(dir));
        assertTrue(acces.peutVoirPaiements(dir));
        assertTrue(acces.peutVoirStock(dir));
    }

    @Test
    void employeSimpleNeConsulteQueSesPropresDemandes() {
        Utilisateur fara = employeAchats();       // employé, département Achats (2)
        Utilisateur tiana = representantInfo();   // représentant, département Informatique (4)

        Integer daFara = daService.createDA(daForm("DA privée Fara"), fara);
        Integer daTiana = daService.createDA(daForm("DA département Informatique"), tiana);

        assertTrue(acces.peutVoirDa(fara, daService.get(daFara)));
        assertFalse(acces.peutVoirDa(fara, daService.get(daTiana)));
        assertTrue(acces.peutVoirDa(tiana, daService.get(daTiana)));
        assertFalse(acces.peutVoirDa(tiana, daService.get(daFara)));

        // Liste employé : uniquement ses DA
        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("da-list", daController.list(null, null, null, 0, 100, fara, model));
        @SuppressWarnings("unchecked")
        org.springframework.data.domain.Page<DemandeAchat> page =
                (org.springframework.data.domain.Page<DemandeAchat>) model.get("resultats");
        assertNotNull(page);
        assertTrue(page.getContent().stream().allMatch(d -> d.getIdEmploye().equals(fara.getIdEmployee())));
        assertTrue(page.getContent().stream().anyMatch(d -> d.getId().equals(daFara)));
        assertTrue(page.getContent().stream().noneMatch(d -> d.getId().equals(daTiana)));
        assertEquals(false, model.get("peutExporterDa"));

        // Fiche : sa DA OK, celle d'un autre département refusée
        ExtendedModelMap m1 = new ExtendedModelMap();
        assertEquals("da-fiche", daController.fiche(daFara, fara, m1, new RedirectAttributesModelMap()));
        assertEquals(false, m1.get("peutVoirProformas"));
        assertEquals(false, m1.get("peutVoirBc"));

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        assertEquals("redirect:/da", daController.fiche(daTiana, fara, new ExtendedModelMap(), ra));
        assertNotNull(ra.getFlashAttributes().get("error"));

        // Chef du département Informatique : voit la DA de Tiana, pas celle de Fara (Achats)
        assertTrue(acces.peutVoirDa(chefInfo(), daService.get(daTiana)));
        assertFalse(acces.peutVoirDa(chefInfo(), daService.get(daFara)));
        assertEquals("da-fiche", daController.fiche(daTiana, chefInfo(), new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals(true, acces.peutValiderHierarchie(chefInfo(), daService.get(daTiana)));
        assertEquals(false, acces.peutValiderHierarchie(chefInfo(), daService.get(daFara)));

        // Un employé ne peut pas ouvrir un formulaire de validation hiérarchique
        RedirectAttributesModelMap raVal = new RedirectAttributesModelMap();
        assertEquals("redirect:/da/" + daFara,
                daController.validationForm(daFara, fara, new ExtendedModelMap(), raVal));
        assertNotNull(raVal.getFlashAttributes().get("error"));
    }

    @Test
    void routesDeConsultationRefuseesAuxRolesNonAutorises() {
        Utilisateur fara = employeAchats();
        Utilisateur chef = chefInfo();
        Utilisateur mag = magasinier();
        Utilisateur ach = achat();
        Utilisateur fin = finance();
        Utilisateur dir = direction();

        Integer idBc = bcRepo.findAll().get(0).getId();
        Integer idFacture = factureRepo.findAll().get(0).getId();
        Integer idDaTiana = daService.createDA(daForm("DA contrôle accès"), representantInfo());

        // Un employé simple n'accède ni aux listes ni aux fiches BC/BL/BR/factures, ni aux paiements/stock/proformas
        Utilisateur u = fara;
        RedirectAttributesModelMap r1 = new RedirectAttributesModelMap();
        assertEquals("redirect:/", bcController.list(null, null, null, 0, 10, u, new ExtendedModelMap(), r1));
        assertNotNull(r1.getFlashAttributes().get("error"));
        assertEquals("redirect:/", bcController.fiche(idBc, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", blController.list(null, null, 0, 10, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", brController.list(null, null, 0, 10, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", factureController.list(null, null, null, 0, 10, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", factureController.fiche(idFacture, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", paiementController.list(null, null, null, 0, 10, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", proformaController.list(null, null, null, null, 0, 10, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", stockController.stock(null, null, null, null, null, u, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        RedirectAttributesModelMap raProp = new RedirectAttributesModelMap();
        assertEquals("redirect:/da/" + idDaTiana,
                daController.proposition(idDaTiana, u, new ExtendedModelMap(), raProp));
        assertNotNull(raProp.getFlashAttributes().get("error"));

        // Un chef de département garde les listes aval interdites, mais peut suivre en lecture seule
        // les documents liés aux DA de son département (vérifié dans le test dédié au suivi).
        assertEquals("redirect:/", bcController.list(null, null, null, 0, 10, chef, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", paiementController.list(null, null, null, 0, 10, chef, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", proformaController.list(null, null, null, null, 0, 10, chef, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", stockController.stock(null, null, null, null, null, chef, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        RedirectAttributesModelMap raPropChef = new RedirectAttributesModelMap();
        assertEquals("redirect:/da/" + idDaTiana,
                daController.proposition(idDaTiana, chef, new ExtendedModelMap(), raPropChef));
        assertNotNull(raPropChef.getFlashAttributes().get("error"));

        // Magasinier : BC/BL/BR/stock OK, factures et paiements refusés
        assertEquals("bc-list", bcController.list(null, null, null, 0, 10, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("bl-list", blController.list(null, null, 0, 10, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("br-list", brController.list(null, null, 0, 10, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("stock-list", stockController.stock(null, null, null, null, null, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", factureController.list(null, null, null, 0, 10, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", paiementController.list(null, null, null, 0, 10, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Achat : factures OK, paiements refusés
        assertEquals("facture-list", factureController.list(null, null, null, 0, 10, ach, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("da-proforma-list",
                proformaController.list(null, null, null, null, 0, 10, ach, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", paiementController.list(null, null, null, 0, 10, ach, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Finance : BC/BL/BR/factures/paiements/stock OK, proformas refusés, saisie BC refusée
        assertEquals("bc-list", bcController.list(null, null, null, 0, 10, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("facture-list", factureController.list(null, null, null, 0, 10, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("paiement-list", paiementController.list(null, null, null, 0, 10, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/", proformaController.list(null, null, null, null, 0, 10, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/bc", bcController.form(null, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Direction : accès complet
        assertEquals("bc-list", bcController.list(null, null, null, 0, 10, dir, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("paiement-list", paiementController.list(null, null, null, 0, 10, dir, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("da-proforma-list", proformaController.list(null, null, null, null, 0, 10, dir, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Validation achat réservée au service achat / direction
        RedirectAttributesModelMap raVa = new RedirectAttributesModelMap();
        assertEquals("redirect:/da/" + idDaTiana,
                validationAchatController.validationForm(idDaTiana, fara, new ExtendedModelMap(), raVa));
        assertNotNull(raVa.getFlashAttributes().get("error"));
        assertEquals("da-validation-achat",
                validationAchatController.validationForm(idDaTiana, ach, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Formulaires de saisie refusés hors rôle
        assertEquals("redirect:/bc", bcController.form(null, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/facture", factureController.form(null, mag, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/paiement", paiementController.form(null, ach, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/bl", blController.form(null, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
        assertEquals("redirect:/br", brController.form(null, fin, new ExtendedModelMap(), new RedirectAttributesModelMap()));
    }

    @Test
    void exportsFiltresSelonRoleEtPerimetre() throws Exception {
        Utilisateur fara = employeAchats();
        Utilisateur tiana = representantInfo();
        Utilisateur fin = finance();
        Utilisateur dir = direction();

        Integer daFara = daService.createDA(daForm("DA export Fara"), fara);

        // Un employé ne peut pas exporter la liste globale des DA
        MockHttpServletResponse r1 = new MockHttpServletResponse();
        exportController.exportList("da", "csv", Map.of(), fara, r1);
        assertEquals(403, r1.getStatus());

        // Un employé ne peut pas exporter les listes factures / paiements / BC
        MockHttpServletResponse r2 = new MockHttpServletResponse();
        exportController.exportList("facture", "csv", Map.of(), fara, r2);
        assertEquals(403, r2.getStatus());
        MockHttpServletResponse r3 = new MockHttpServletResponse();
        exportController.exportList("paiement", "csv", Map.of(), achat(), r3);
        assertEquals(403, r3.getStatus());

        // Document DA d'un autre département refusé
        MockHttpServletResponse r4 = new MockHttpServletResponse();
        exportController.exportDocument("da", daFara, "pdf", tiana, r4);
        assertEquals(403, r4.getStatus());

        // Le demandeur peut exporter sa propre DA ; la finance peut exporter les listes factures/paiements
        MockHttpServletResponse r5 = new MockHttpServletResponse();
        exportController.exportDocument("da", daFara, "csv", fara, r5);
        assertEquals(200, r5.getStatus());
        MockHttpServletResponse r6 = new MockHttpServletResponse();
        exportController.exportList("facture", "csv", Map.of(), fin, r6);
        assertEquals(200, r6.getStatus());
        MockHttpServletResponse r7 = new MockHttpServletResponse();
        exportController.exportList("paiement", "csv", Map.of(), fin, r7);
        assertEquals(200, r7.getStatus());

        // Direction : exports globaux autorisés
        MockHttpServletResponse r8 = new MockHttpServletResponse();
        exportController.exportList("da", "csv", Map.of(), dir, r8);
        assertEquals(200, r8.getStatus());
        MockHttpServletResponse r9 = new MockHttpServletResponse();
        exportController.exportList("audit", "csv", Map.of(), dir, r9);
        assertEquals(200, r9.getStatus());
        // Audit refusé à l'employé
        MockHttpServletResponse r10 = new MockHttpServletResponse();
        exportController.exportList("audit", "csv", Map.of(), fara, r10);
        assertEquals(403, r10.getStatus());
    }

    @Test
    void tableauDeBordEstFiltreSelonLePerimetre() {
        Utilisateur fara = employeAchats();
        daService.createDA(daForm("DA dashboard Fara"), fara);

        MockHttpSession sessionFara = new MockHttpSession();
        sessionFara.setAttribute(SessionKeys.USER, fara);
        ExtendedModelMap modelFara = new ExtendedModelMap();
        assertEquals("dashboard", homeController.dashboard(modelFara, sessionFara));

        @SuppressWarnings("unchecked")
        List<DemandeAchat> dernieresFara = (List<DemandeAchat>) modelFara.get("dernieresDa");
        assertNotNull(dernieresFara);
        assertTrue(dernieresFara.stream().allMatch(d -> d.getIdEmploye().equals(fara.getIdEmployee())));
        assertTrue(((List<?>) modelFara.get("alertesStock")).isEmpty());
        assertEquals(0L, modelFara.get("nbBc"));
        assertEquals(0L, modelFara.get("nbFactures"));

        MockHttpSession sessionDir = new MockHttpSession();
        sessionDir.setAttribute(SessionKeys.USER, direction());
        ExtendedModelMap modelDir = new ExtendedModelMap();
        assertEquals("dashboard", homeController.dashboard(modelDir, sessionDir));
        assertTrue(((Long) modelDir.get("nbBc")) > 0);
        @SuppressWarnings("unchecked")
        List<DemandeAchat> dernieresDir = (List<DemandeAchat>) modelDir.get("dernieresDa");
        assertFalse(dernieresDir.isEmpty());
        assertTrue(((Long) modelDir.get("nbDa")) >= ((Long) modelFara.get("nbDa")));
    }

    @Test
    void emetteurConsulteEnLectureSeuleLEvolutionDeSaDemande() {
        Utilisateur solofo = chefInfo();       // département Informatique (4) : DA1 visible
        Utilisateur fara = employeAchats();    // employé Achats (2) : DA1 non visible
        Utilisateur direction = direction();

        BonDeCommande bcInfo = bcRepo.findAll().stream()
                .filter(b -> daService.get(b.getIdDemandeAchat()).getIdDepartement() == 4)
                .findFirst().orElseThrow();
        Integer idDaInfo = bcInfo.getIdDemandeAchat();

        // Fiche BC en lecture seule pour l'émetteur / chef du département émetteur
        ExtendedModelMap mBc = new ExtendedModelMap();
        assertEquals("bc-fiche", bcController.fiche(bcInfo.getId(), solofo, mBc, new RedirectAttributesModelMap()));
        assertEquals(true, mBc.get("lectureSeule"));
        assertEquals(false, mBc.get("peutVoirProforma"));
        assertEquals("redirect:/", bcController.fiche(bcInfo.getId(), fara, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // Fiches BL / BR / facture liées : lecture seule autorisée pour l'émetteur, export et actions masqués
        List<BonDeLivraison> bls = blRepo.findByIdBCOrderByDateDescIdDesc(bcInfo.getId());
        assertFalse(bls.isEmpty());
        ExtendedModelMap mBl = new ExtendedModelMap();
        assertEquals("bl-fiche", blController.fiche(bls.get(0).getId(), solofo, mBl, new RedirectAttributesModelMap()));
        assertEquals(true, mBl.get("lectureSeule"));
        assertEquals("redirect:/", blController.fiche(bls.get(0).getId(), fara, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        List<BonDeReception> brs = brRepo.findByIdBCOrderByDateDescIdDesc(bcInfo.getId());
        assertFalse(brs.isEmpty());
        ExtendedModelMap mBr = new ExtendedModelMap();
        assertEquals("br-fiche", brController.fiche(brs.get(0).getId(), solofo, mBr, new RedirectAttributesModelMap()));
        assertEquals(true, mBr.get("lectureSeule"));
        assertEquals("redirect:/", brController.fiche(brs.get(0).getId(), fara, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        Facture factureLiee = brs.stream()
                .flatMap(br -> factureRepo.findByIdBROrderByIdDesc(br.getId()).stream())
                .findFirst().orElseThrow();
        ExtendedModelMap mFac = new ExtendedModelMap();
        assertEquals("facture-fiche", factureController.fiche(factureLiee.getId(), solofo, mFac, new RedirectAttributesModelMap()));
        assertEquals(true, mFac.get("lectureSeule"));
        assertEquals(false, mFac.get("peutVoirPaiements"));
        assertEquals("redirect:/", factureController.fiche(factureLiee.getId(), fara, new ExtendedModelMap(), new RedirectAttributesModelMap()));

        // La fiche DA expose le suivi complet même à un rôle non acheteur
        ExtendedModelMap mDa = new ExtendedModelMap();
        assertEquals("da-fiche", daController.fiche(idDaInfo, solofo, mDa, new RedirectAttributesModelMap()));
        SuiviDemande suivi = (SuiviDemande) mDa.get("suivi");
        assertNotNull(suivi);
        assertFalse(suivi.getBcs().isEmpty());
        assertFalse(suivi.getBls().isEmpty());
        assertFalse(suivi.getBrs().isEmpty());
        assertFalse(suivi.getFactures().isEmpty());
        assertFalse(suivi.getEtape().isBlank());
        assertTrue(suivi.getProgression() > 0);

        // Page /suivi : filtrée au périmètre de l'utilisateur
        ExtendedModelMap mSuiviChef = new ExtendedModelMap();
        assertEquals("suivi-list", suiviController.suivi(solofo, mSuiviChef));
        @SuppressWarnings("unchecked")
        List<SuiviDemande> suivisChef = (List<SuiviDemande>) mSuiviChef.get("demandes");
        assertFalse(suivisChef.isEmpty());
        assertTrue(suivisChef.stream().allMatch(s -> s.getDa().getIdDepartement() == 4));

        ExtendedModelMap mSuiviFara = new ExtendedModelMap();
        assertEquals("suivi-list", suiviController.suivi(fara, mSuiviFara));
        @SuppressWarnings("unchecked")
        List<SuiviDemande> suivisFara = (List<SuiviDemande>) mSuiviFara.get("demandes");
        assertTrue(suivisFara.stream().allMatch(s -> s.getDa().getIdEmploye().equals(fara.getIdEmployee())));

        ExtendedModelMap mSuiviDir = new ExtendedModelMap();
        assertEquals("suivi-list", suiviController.suivi(direction, mSuiviDir));
        @SuppressWarnings("unchecked")
        List<SuiviDemande> suivisDir = (List<SuiviDemande>) mSuiviDir.get("demandes");
        assertTrue(suivisDir.size() >= suivisChef.size());
    }

    @Test
    void notificationRedirectionInterneSecuriseeEtProprietaire() {
        Utilisateur fara = employeAchats();
        Notification n = notificationService.creer(fara.getId(), "TEST_NOTIF", "Titre", "Message", "/suivi", "REF");
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        // Une tentative de redirection externe (//evil...) est ignorée au profit du lien interne de la notification
        assertEquals("redirect:/suivi", notificationController.lire(n.getId(), "//evil.example/phish", fara, ra));
        // Un autre utilisateur ne peut pas marquer la notification comme lue
        assertNull(notificationService.marquerLue(n.getId(), direction()));
        // Un retour interne normal reste autorisé
        assertEquals("redirect:/da", notificationController.lire(n.getId(), "/da", fara, ra));
        // Sans retour valide et sans lien, retour à la liste des notifications
        Notification sansLien = notificationService.creer(fara.getId(), "TEST_NOTIF", "Titre", "Message", null, "REF");
        assertEquals("redirect:/notifications", notificationController.lire(sansLien.getId(), "https://evil.example", fara, ra));
    }
}
