package com.tovo.stock;

import com.tovo.stock.dto.ExportData;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.Article;
import com.tovo.stock.entity.DemandeAchat;
import com.tovo.stock.entity.DemandeAchatDetail;
import com.tovo.stock.entity.ProduitCandidat;
import com.tovo.stock.entity.SeuilApprobation;
import com.tovo.stock.entity.Stock;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.ArticleRepository;
import com.tovo.stock.repository.HistoriquePrixArticleRepository;
import com.tovo.stock.repository.ProduitCandidatRepository;
import com.tovo.stock.repository.StockRepository;
import com.tovo.stock.repository.TypeStockRepository;
import com.tovo.stock.repository.UtilisateurRepository;
import com.tovo.stock.controller.ArticleController;
import com.tovo.stock.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FunctionalTests {

    @Autowired ApprobationService approbationService;
    @Autowired DemandeAchatService daService;
    @Autowired StockService stockService;
    @Autowired StockRepository stockRepo;
    @Autowired TypeStockRepository typeStockRepo;
    @Autowired AuditService auditService;
    @Autowired DataExportService dataExportService;
    @Autowired DocumentExportService documentExportService;
    @Autowired ExportService exportService;
    @Autowired UtilisateurRepository utilisateurRepo;
    @Autowired ValidationAchatService validationAchatService;
    @Autowired ProduitCandidatRepository candidatRepo;
    @Autowired ArticleRepository articleRepo;
    @Autowired com.tovo.stock.repository.DemandeAchatDetailRepository detailRepo;
    @Autowired HistoriquePrixArticleRepository histPrixRepo;
    @Autowired ArticleController articleController;
    @Autowired BonLivraisonService bonLivraisonService;
    @Autowired BonReceptionService bonReceptionService;
    @Autowired BonCommandeService bonCommandeService;
    @Autowired LookupService lookup;
    @Autowired NotificationService notificationService;

    @Test
    void niveauxApprobationRespectentLesSeuilsEtLeCumul() {
        List<SeuilApprobation> n750k = approbationService.niveauxRequis(new BigDecimal("750000"));
        assertEquals(1, n750k.size());
        assertEquals(1, n750k.get(0).getNiveau());

        List<SeuilApprobation> n3_2m = approbationService.niveauxRequis(new BigDecimal("3200000"));
        assertEquals(List.of(1, 2), n3_2m.stream().map(SeuilApprobation::getNiveau).toList());

        List<SeuilApprobation> n30m = approbationService.niveauxRequis(new BigDecimal("30000000"));
        assertEquals(List.of(1, 2, 3), n30m.stream().map(SeuilApprobation::getNiveau).toList());
    }

    @Test
    void stockRefuseUneSortieQuiRendraitLeStockNegatif() {
        Integer idDispo = typeStockRepo.findByVal("disponible").orElseThrow().getId();
        Stock avant = stockRepo.findByIdArticleAndIdTypeStock(1, idDispo).orElseThrow();
        int stockInitial = avant.getNbre();
        assertThrows(IllegalArgumentException.class,
                () -> stockService.mouvementStock(1, idDispo, "sortie", stockInitial + 1, "Test sortie interdite", LocalDateTime.now()));
        stockService.mouvementStock(1, idDispo, "entree", 5, "Test entree", LocalDateTime.now());
        stockService.mouvementStock(1, idDispo, "sortie", 5, "Test sortie", LocalDateTime.now());
        Stock apres = stockRepo.findByIdArticleAndIdTypeStock(1, idDispo).orElseThrow();
        assertEquals(stockInitial, apres.getNbre());
    }

    @Test
    void creationDaEtValidationSontAuditeesEtCreateurNePeutPasValider() {
        Utilisateur tiana = utilisateurRepo.findById(6).orElseThrow();
        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(10));
        form.setMontant(new BigDecimal("1500000"));
        form.setIdCentreCout(1);
        form.setJustification("Test fonctionnel audit");
        Forms.LigneDa l = new Forms.LigneDa();
        l.setIdArticle(10);
        l.setQuantite(2);
        form.setLignes(List.of(l));

        Integer idDa = daService.createDA(form, tiana);
        DemandeAchat da = daService.get(idDa);
        assertEquals("creee", daService.statutVal(idDa));

        // Le créateur ne peut pas être approbateur
        assertThrows(IllegalArgumentException.class,
                () -> approbationService.validerHierarchie(da, tiana.getIdEmployee(), true, "auto-validation"));

        // Le journal d'audit contient la création
        String ref = "DA-" + String.format("%06d", idDa);
        var logs = auditService.rechercher(ref, "CREATION_DA", null, tiana.getId(), null, null, 0, 20).getContent();
        assertFalse(logs.isEmpty());
        assertEquals("creee", logs.get(0).getEtatApres());
        assertEquals(1, form.getIdCentreCout());
    }

    @Test
    void exportsListesEtDocumentsProduisentDesFichiersValidesDansTousLesFormats() {
        ExportData liste = dataExportService.buildList("da", Map.of("statutId", "1"));
        assertFalse(liste.getRows().isEmpty());
        ExportData facture = documentExportService.build("facture", 1);
        assertEquals("FAC000667", facture.getMeta().stream().filter(m -> m[0].equals("Numéro")).findFirst().orElseThrow()[1]);
        assertFalse(facture.getRows().isEmpty());

        for (String fmt : List.of("pdf", "csv", "xlsx", "xls")) {
            MockHttpServletResponse r1 = new MockHttpServletResponse();
            exportService.export(liste, fmt, "Test Direction", r1);
            assertEquals(200, r1.getStatus());
            assertTrue(r1.getContentAsByteArray().length > 100, "Export liste vide pour " + fmt);
            assertTrue(r1.getHeader("Content-Disposition").contains("attachment"));
            verifierSignature(r1, fmt);

            MockHttpServletResponse r2 = new MockHttpServletResponse();
            exportService.export(facture, fmt, "Test Direction", r2);
            assertEquals(200, r2.getStatus());
            assertTrue(r2.getContentAsByteArray().length > 100, "Export document vide pour " + fmt);
            verifierSignature(r2, fmt);
        }
    }

    private void verifierSignature(MockHttpServletResponse response, String fmt) {
        byte[] bytes = response.getContentAsByteArray();
        switch (fmt) {
            case "pdf" -> assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
            case "csv" -> {
                assertTrue(response.getContentType().contains("text/csv"));
                String text = new String(bytes, StandardCharsets.UTF_8);
                assertTrue(text.startsWith("\uFEFF"));
            }
            case "xlsx" -> {
                assertEquals(0x50, bytes[0] & 0xFF);
                assertEquals(0x4B, bytes[1] & 0xFF);
            }
            case "xls" -> {
                assertEquals(0xD0, bytes[0] & 0xFF);
                assertEquals(0xCF, bytes[1] & 0xFF);
            }
            default -> fail("Format inconnu");
        }
    }

    @Test
    void propositionPrixNouveauProduitValidationAchatEtCatalogue() {
        Utilisateur tiana = utilisateurRepo.findById(6).orElseThrow(); // demandeur
        Utilisateur toky = utilisateurRepo.findById(2).orElseThrow();  // achat
        long nbArticlesAvant = articleRepo.count();

        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(15));
        form.setIdCentreCout(1);
        form.setJustification("Test proposition de prix et produit hors catalogue");
        Article articleSansPrix = articleRepo.findAll().stream()
                .filter(a -> (a.getActif() == null || a.getActif()) && a.getPrixReference() == null)
                .findFirst().orElseGet(() -> {
                    Article a = articleRepo.findById(3).orElseThrow();
                    a.setPrixReference(null);
                    a.setSourcePrixReference(null);
                    return articleRepo.save(a);
                });
        Integer idArticleSansPrix = articleSansPrix.getId();
        Forms.LigneDa l1 = new Forms.LigneDa();
        l1.setTypeLigne("CATALOGUE"); l1.setIdArticle(10); l1.setQuantite(2);
        Forms.LigneDa l2 = new Forms.LigneDa();
        l2.setTypeLigne("CATALOGUE"); l2.setIdArticle(idArticleSansPrix); l2.setQuantite(4); // article sans prix
        Forms.LigneDa l3 = new Forms.LigneDa();
        l3.setTypeLigne("NOUVEAU_PRODUIT"); l3.setDesignation("Produit test hors catalogue");
        l3.setDescription("Description test"); l3.setCaracteristiques("Caractéristiques test");
        l3.setIdCategorie(1); l3.setUnite("pièce"); l3.setQuantite(2); l3.setPrixIndicatif(new BigDecimal("1500000"));
        form.setLignes(List.of(l1, l2, l3));

        Integer idDa = daService.createDA(form, tiana);
        assertEquals("en_validation_achat", daService.statutVal(idDa));
        DemandeAchat da = daService.get(idDa);
        assertEquals(0, new BigDecimal("4800000").multiply(BigDecimal.valueOf(2))
                .add(new BigDecimal("1500000").multiply(BigDecimal.valueOf(2))).compareTo(da.getMontant()));

        List<DemandeAchatDetail> details = daService.details(idDa);
        assertEquals(3, details.size());
        DemandeAchatDetail dPc = details.stream().filter(d -> Integer.valueOf(10).equals(d.getIdArticle())).findFirst().orElseThrow();
        DemandeAchatDetail dSansPrix = details.stream().filter(d -> idArticleSansPrix.equals(d.getIdArticle())).findFirst().orElseThrow();
        DemandeAchatDetail dNouveau = details.stream().filter(d -> "NOUVEAU_PRODUIT".equals(d.getTypeLigne())).findFirst().orElseThrow();
        assertEquals("VALIDE_CATALOGUE", dPc.getPrixStatut());
        assertEquals("A_VALIDER", dSansPrix.getPrixStatut());
        assertEquals("ESTIME_A_CONFIRMER", dNouveau.getPrixStatut());

        ProduitCandidat candidat = candidatRepo.findByIdDemandeAchatDetail(dNouveau.getId()).orElseThrow();
        assertEquals("EN_ATTENTE", candidat.getStatut());

        // Validation du prix de l'article existant sans prix
        validationAchatService.validerPrixLigne(idDa, dSansPrix.getId(), new BigDecimal("85000"), "Prix confirmé", toky);
        assertEquals(new BigDecimal("85000.00"), articleRepo.findById(idArticleSansPrix).orElseThrow().getPrixReference());
        assertEquals("en_validation_achat", daService.statutVal(idDa));

        // Validation du produit candidat : création d'un nouvel article au catalogue
        validationAchatService.validerCandidat(idDa, candidat.getId(), "Produit test hors catalogue",
                "Description test", "Caractéristiques test", 1, "pièce", new BigDecimal("1600000"),
                null, "Produit et prix validés", toky);
        assertEquals("validee_achat", daService.statutVal(idDa));
        assertEquals(nbArticlesAvant + 1, articleRepo.count());
        Article nouvelArticle = articleRepo.findByDesignationNormalisee(PrixEstimationService.normaliser("Produit test hors catalogue")).orElseThrow();
        assertEquals(new BigDecimal("1600000.00"), nouvelArticle.getPrixReference());
        assertEquals("VALIDE_ACHAT", detailRepo.findById(dNouveau.getId()).orElseThrow().getPrixStatut());
        assertEquals(nouvelArticle.getId(), detailRepo.findById(dNouveau.getId()).orElseThrow().getIdArticle());

        // Le total est recalculé automatiquement
        BigDecimal attendu = new BigDecimal("4800000").multiply(BigDecimal.valueOf(2))
                .add(new BigDecimal("85000").multiply(BigDecimal.valueOf(4)))
                .add(new BigDecimal("1600000").multiply(BigDecimal.valueOf(2)));
        assertEquals(0, attendu.compareTo(daService.get(idDa).getMontant()));
        String refNotif = "DA-" + String.format("%06d", idDa);
        assertTrue(notificationService.lister(toky).stream()
                .anyMatch(n -> "DA_VALIDATION_ACHAT".equals(n.getType()) && refNotif.equals(n.getReference())));
        assertTrue(notificationService.lister(tiana).stream()
                .anyMatch(n -> "VALIDATION_ACHAT".equals(n.getType()) && refNotif.equals(n.getReference())));
    }

    @Test
    void daCreeeParDirectionEstAutoApprouvee() {
        Utilisateur hery = utilisateurRepo.findById(1).orElseThrow(); // direction
        Utilisateur jean = utilisateurRepo.findById(3).orElseThrow(); // magasinier
        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(15));
        form.setIdCentreCout(1);
        form.setJustification("Test auto-approbation direction");
        Forms.LigneDa l = new Forms.LigneDa();
        l.setTypeLigne("CATALOGUE"); l.setIdArticle(10); l.setQuantite(1);
        form.setLignes(List.of(l));

        Integer idDa = daService.createDA(form, hery);
        assertEquals("validee", daService.statutVal(idDa));
        String ref = "DA-" + String.format("%06d", idDa);
        var logs = auditService.rechercher(ref, "AUTO_APPROBATION_DA", null, hery.getId(), null, null, 0, 20).getContent();
        assertFalse(logs.isEmpty());
        assertEquals("creee", logs.get(0).getEtatAvant());
        assertEquals("validee", logs.get(0).getEtatApres());
        assertThrows(IllegalStateException.class, () -> daService.validationHierarchique(idDa, hery, true, "self"));

        // La DA auto-approuvée peut immédiatement passer à la vérification du stock
        daService.verifierStock(idDa, jean);
        assertEquals("fini", daService.statutVal(idDa));
    }

    @Test
    void daDirectionAvecProduitHorsCatalogueAutoApprouveeApresValidationAchat() {
        Utilisateur hery = utilisateurRepo.findById(1).orElseThrow(); // direction
        Utilisateur toky = utilisateurRepo.findById(2).orElseThrow(); // achat
        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(15));
        form.setIdCentreCout(1);
        form.setJustification("Test auto-approbation direction avec produit hors catalogue");
        Forms.LigneDa l = new Forms.LigneDa();
        l.setTypeLigne("NOUVEAU_PRODUIT");
        l.setDesignation("Produit auto approbation direction");
        l.setDescription("Description test");
        l.setIdCategorie(1);
        l.setUnite("pièce");
        l.setQuantite(1);
        l.setPrixIndicatif(new BigDecimal("500000"));
        form.setLignes(List.of(l));

        Integer idDa = daService.createDA(form, hery);
        assertEquals("en_validation_achat", daService.statutVal(idDa));
        DemandeAchatDetail detail = daService.details(idDa).get(0);
        ProduitCandidat candidat = candidatRepo.findByIdDemandeAchatDetail(detail.getId()).orElseThrow();

        validationAchatService.validerCandidat(idDa, candidat.getId(), "Produit auto approbation direction",
                "Description test", null, 1, "pièce", new BigDecimal("550000"), null,
                "Produit et prix validés", toky);
        assertEquals("validee", daService.statutVal(idDa));
        String ref = "DA-" + String.format("%06d", idDa);
        var logs = auditService.rechercher(ref, "AUTO_APPROBATION_DA", null, null, null, null, 0, 20).getContent();
        assertFalse(logs.isEmpty());
        assertEquals("validee", logs.get(0).getEtatApres());
    }

    @Test
    void modificationManuelleDuPrixDepuisLeCatalogue() {
        Utilisateur toky = utilisateurRepo.findById(2).orElseThrow();
        Article clavier = articleRepo.findById(12).orElseThrow();
        // Dans un test transactionnel (rollback final), on force l'absence de prix pour être indépendant des données locales
        clavier.setPrixReference(null);
        clavier.setSourcePrixReference(null);
        articleRepo.save(clavier);
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        articleController.modifierPrix(12, new BigDecimal("45000"), "Nouveau tarif test", toky, ra);
        Article apres = articleRepo.findById(12).orElseThrow();
        assertEquals(new BigDecimal("45000.00"), apres.getPrixReference());
        assertEquals("MANUEL", apres.getSourcePrixReference());
        assertFalse(histPrixRepo.findByIdArticleOrderByDatePrixDescIdDesc(12).isEmpty());
    }

    @Test
    void receptionAvecRefusPuisRemplacementDuReliquatAccepte() {
        Utilisateur jean = utilisateurRepo.findById(3).orElseThrow(); // magasinier
        // BC-000003 (DA-000002) en attente : 2 exemplaires de l'article 16 commandés
        Forms.BlForm bl1 = new Forms.BlForm();
        bl1.setIdBC(3);
        bl1.setDate(LocalDate.now());
        Forms.LigneQte lq1 = new Forms.LigneQte();
        lq1.setIdArticle(16); lq1.setQuantite(2);
        bl1.setLignes(List.of(lq1));
        Integer idBl1 = bonLivraisonService.createBL(bl1, jean);

        Forms.BrForm br1 = new Forms.BrForm();
        br1.setIdBC(3); br1.setIdBL(idBl1); br1.setDate(LocalDate.now());
        Forms.LigneBr lbr1 = new Forms.LigneBr();
        lbr1.setIdArticle(16); lbr1.setQuantiteRecue(2); lbr1.setQuantiteAcceptee(1);
        br1.setLignes(List.of(lbr1));
        bonReceptionService.createBR(br1, jean);

        // Reliquat accepté = 1 (le refusé est en quarantaine, pas encore retourné)
        assertEquals(1, bonLivraisonService.resteALivrer(3, 16));

        Forms.BlForm bl2 = new Forms.BlForm();
        bl2.setIdBC(3); bl2.setDate(LocalDate.now());
        Forms.LigneQte lq2 = new Forms.LigneQte();
        lq2.setIdArticle(16); lq2.setQuantite(1);
        bl2.setLignes(List.of(lq2));
        Integer idBl2 = bonLivraisonService.createBL(bl2, jean);

        Forms.BrForm br2 = new Forms.BrForm();
        br2.setIdBC(3); br2.setIdBL(idBl2); br2.setDate(LocalDate.now());
        Forms.LigneBr lbr2 = new Forms.LigneBr();
        lbr2.setIdArticle(16); lbr2.setQuantiteRecue(1); lbr2.setQuantiteAcceptee(1);
        br2.setLignes(List.of(lbr2));
        // Ne doit plus lever « Cumul reçu supérieur à la quantité commandée »
        bonReceptionService.createBR(br2, jean);
        assertEquals("partiellement_recu", bonCommandeService.statutVal(3));
        // Réception complète de la 2e ligne du BC (article 17) pour solder le BC
        Forms.BlForm bl3 = new Forms.BlForm();
        bl3.setIdBC(3); bl3.setDate(LocalDate.now());
        Forms.LigneQte lq3 = new Forms.LigneQte();
        lq3.setIdArticle(17); lq3.setQuantite(2);
        bl3.setLignes(List.of(lq3));
        Integer idBl3 = bonLivraisonService.createBL(bl3, jean);
        Forms.BrForm br3 = new Forms.BrForm();
        br3.setIdBC(3); br3.setIdBL(idBl3); br3.setDate(LocalDate.now());
        Forms.LigneBr lbr3 = new Forms.LigneBr();
        lbr3.setIdArticle(17); lbr3.setQuantiteRecue(2); lbr3.setQuantiteAcceptee(2);
        br3.setLignes(List.of(lbr3));
        bonReceptionService.createBR(br3, jean);
        assertEquals("solde", bonCommandeService.statutVal(3));
    }

    @Test
    void detailLivreStockRecuFournisseurEtReliquatReel() {
        // DA-000001 : PC demandés 10, livrés stock 6, acceptés fournisseur 4 (BR1 2 + BR2 2)
        assertEquals(6, detailRepo.findByIdDemandeAchat(1).stream()
                .filter(d -> Integer.valueOf(10).equals(d.getIdArticle())).findFirst().orElseThrow().getQuantiteLivree());
        assertEquals(4, lookup.quantiteAccepteeFournisseurDaArticle(1, 10));
        // DA-000008 : paperboards demandés 4, stock 0, acceptés fournisseur 4
        assertEquals(0, detailRepo.findByIdDemandeAchat(8).stream()
                .filter(d -> Integer.valueOf(17).equals(d.getIdArticle())).findFirst().orElseThrow().getQuantiteLivree());
        assertEquals(4, lookup.quantiteAccepteeFournisseurDaArticle(8, 17));
    }

    @Test
    void notificationsInternesCreeesEtMarqueesCommeLues() {
        Utilisateur tiana = utilisateurRepo.findById(6).orElseThrow();
        long avant = notificationService.compterNonLues(tiana);
        var n = notificationService.creer(tiana.getId(), "TEST_NOTIF", "Titre test", "Message de test", "/da/1", "DA-000001");
        assertEquals(avant + 1, notificationService.compterNonLues(tiana));
        assertTrue(notificationService.nonLues(tiana).stream().anyMatch(x -> x.getId().equals(n.getId())));
        notificationService.marquerLue(n.getId(), tiana);
        assertTrue(notificationService.nonLues(tiana).stream().noneMatch(x -> x.getId().equals(n.getId())));
        Utilisateur autre = utilisateurRepo.findById(1).orElseThrow();
        assertNull(notificationService.marquerLue(n.getId(), autre));
    }
}
