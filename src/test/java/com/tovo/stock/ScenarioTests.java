package com.tovo.stock;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.OffreScore;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Scénarios fonctionnels complets : commande → livraison → réception → facture → paiement,
 * ainsi que les principaux cas d'erreur et cas particuliers.
 */
@SpringBootTest
@Transactional
class ScenarioTests {

    @Autowired DemandeAchatService daService;
    @Autowired ValidationAchatService validationAchatService;
    @Autowired ProduitCandidatService candidatService;
    @Autowired ProformaService proformaService;
    @Autowired BonCommandeService bcService;
    @Autowired BonLivraisonService blService;
    @Autowired BonReceptionService brService;
    @Autowired FactureService factureService;
    @Autowired PaiementService paiementService;
    @Autowired LookupService lookup;
    @Autowired UtilisateurRepository utilisateurRepo;
    @Autowired DemandeAchatRepository daRepo;
    @Autowired DemandeAchatDetailRepository daDetailRepo;
    @Autowired ProduitCandidatRepository candidatRepo;
    @Autowired ArticleRepository articleRepo;
    @Autowired StockRepository stockRepo;
    @Autowired TypeStockRepository typeStockRepo;
    @Autowired BonDeCommandeRepository bcRepo;
    @Autowired BonDeReceptionRepository brRepo;
    @Autowired BonDeRetourRepository retourRepo;
    @Autowired AvoirFournisseurRepository avoirRepo;
    @Autowired FactureRepository factureRepo;
    @Autowired PaiementRepository paiementRepo;
    @Autowired NotificationService notificationService;
    @Autowired ApprobationService approbationService;

    private Utilisateur u(int id) { return utilisateurRepo.findById(id).orElseThrow(); }

    private Forms.DaForm daForm(String centre, Forms.LigneDa... lignes) {
        Forms.DaForm f = new Forms.DaForm();
        f.setDateSouhaitee(LocalDate.now().plusDays(15));
        f.setIdCentreCout(1);
        f.setJustification("Test scénario " + centre);
        f.setLignes(new ArrayList<>(List.of(lignes)));
        return f;
    }

    private Forms.LigneDa ligneArticle(int idArticle, int qte) {
        Forms.LigneDa l = new Forms.LigneDa();
        l.setTypeLigne("CATALOGUE"); l.setIdArticle(idArticle); l.setQuantite(qte);
        return l;
    }

    private Integer creerProforma(Integer idDa, int idFournisseur, int qte, String prix, int delaiLiv, int delaiPay,
                                  Utilisateur achat) {
        Forms.ProformaForm pf = new Forms.ProformaForm();
        pf.setIdDemandeAchat(idDa); pf.setIdFournisseur(idFournisseur);
        pf.setDelaiLivraison(delaiLiv); pf.setDelaiPaiement(delaiPay);
        Forms.LigneProforma l = new Forms.LigneProforma();
        l.setIdArticle(10); l.setQuantite(qte); l.setPrix(new BigDecimal(prix));
        pf.setLignes(List.of(l));
        return proformaService.createProforma(pf, achat);
    }

    @Test
    void fluxCompletCommandeLivraisonReceptionFacturationPaiementEtCasErreurs() {
        Utilisateur tiana = u(6), solofo = u(5), jean = u(3), toky = u(2), lala = u(4), hery = u(1);

        // 1. DA : 10 PC (stock 4 disponible + reliquat 6 à commander)
        Integer idDa = daService.createDA(daForm("SCENARIO-COMPLET", ligneArticle(10, 10)), tiana);
        assertEquals("creee", daService.statutVal(idDa));
        // Rôles / statuts : validation achat impossible, validation hiérarchique par un rôle non autorisé refusée
        assertThrows(IllegalStateException.class, () -> daService.validationHierarchique(idDa, toky, true, "test"));
        daService.validationHierarchique(idDa, solofo, true, "Validée");
        assertEquals("validee", daService.statutVal(idDa));
        assertThrows(IllegalStateException.class, () -> daService.validationHierarchique(idDa, solofo, true, "doublon"));

        String msgStock = daService.verifierStock(idDa, jean);
        assertTrue(msgStock.contains("livrée"));
        DemandeAchatDetail detailDa = daService.details(idDa).get(0);
        assertEquals(4, detailDa.getQuantiteLivree());
        assertEquals("validee", daService.statutVal(idDa));

        // 2. Priorités + 3 proformas + suggestion + choix
        daService.addDeliveryPriority(idDa, tiana, 10);
        daService.addPricePriority(idDa, lala, new BigDecimal("30000000"), 30);
        Integer pf1 = creerProforma(idDa, 1, 6, "4700000", 8, 30, toky);
        Integer pf2 = creerProforma(idDa, 2, 6, "4800000", 6, 45, toky);
        Integer pf3 = creerProforma(idDa, 3, 6, "4650000", 12, 60, toky);
        List<OffreScore> offres = proformaService.suggererMeilleureOffre(idDa);
        assertEquals(3, offres.size());
        OffreScore recommandee = offres.stream().filter(OffreScore::isRecommande).findFirst().orElseThrow();
        Integer idRecommande = recommandee.getProforma().getId();
        // Choix d'une offre non recommandée sans motif => refus
        Integer idNonRecommande = offres.stream().filter(o -> !o.isRecommande()).findFirst().orElseThrow().getProforma().getId();
        assertThrows(IllegalArgumentException.class, () -> proformaService.sendChoice(idDa, idNonRecommande, toky, ""));
        proformaService.sendChoice(idDa, idRecommande, toky, "");
        assertEquals("soumise", daService.statutVal(idDa));

        // 3. Approbation direction + création BC
        daService.approuver(idDa, hery, true, "Approuvé");
        assertEquals("approuvee", daService.statutVal(idDa));
        Proforma pfChoisi = proformaService.get(idRecommande);
        BigDecimal prixUnitaire = pfChoisi.getId().equals(pf2) ? new BigDecimal("4800000")
                : (pfChoisi.getId().equals(pf1) ? new BigDecimal("4700000") : new BigDecimal("4650000"));

        Integer idBC = creerBC(idDa, pfChoisi.getId(), pfChoisi.getIdFournisseur(), prixUnitaire, toky);
        assertEquals("en_attente", bcService.statutVal(idBC));
        // Doublon de BC pour le même proforma refusé
        assertThrows(IllegalStateException.class,
                () -> creerBC(idDa, pfChoisi.getId(), pfChoisi.getIdFournisseur(), prixUnitaire, toky));

        // 4. BL partiel 4 <= 6
        Integer idBL1 = creerBL(idBC, 4, jean);
        // BR1 : reçu 4, accepté 3, refusé 1 (quarantaine)
        Integer idBR1 = creerBR(idBC, idBL1, 4, 3, jean);
        assertEquals("partiellement_recu", bcService.statutVal(idBC));
        assertEquals(3, blService.resteALivrer(idBC, 10));
        // Double réception du même BL refusée
        assertThrows(IllegalStateException.class, () -> creerBR(idBC, idBL1, 1, 1, jean));
        // BL supérieur au reste à livrer (4 > 3) refusé
        assertThrows(IllegalArgumentException.class, () -> creerBL(idBC, 4, jean));
        // Quantité acceptée > reçue refusée (sur un BL temporaire)
        Integer idBLTmp = creerBL(idBC, 1, jean);
        assertThrows(IllegalArgumentException.class, () -> creerBR(idBC, idBLTmp, 1, 2, jean));

        // 5. Bon de retour : contrôles puis retour du refusé (quarantaine) avant facture
        BonDeReceptionDetail detailBr1 = brService.details(idBR1).get(0);
        assertThrows(IllegalArgumentException.class,
                () -> brService.createBonDeRetour(detailBr1.getId(), 1, " ", LocalDate.now(), jean));
        assertThrows(IllegalArgumentException.class,
                () -> brService.createBonDeRetour(detailBr1.getId(), 5, "Trop", LocalDate.now(), jean));
        brService.createBonDeRetour(detailBr1.getId(), 1, "Produit endommagé", LocalDate.now(), jean);
        assertEquals("recu", lookup.valReceptionStatut(brService.getDetail(detailBr1.getId()).getIdStatut()));
        assertTrue(brService.avoirsDeBr(idBR1).isEmpty());

        // 6. BL2 pour le reliquat accepté 3 (dont remplacement du refusé) -> BC soldé, DA fini
        Integer idBL2 = creerBL(idBC, 3, jean);
        Integer idBR2 = creerBR(idBC, idBL2, 3, 3, jean);
        assertEquals("solde", bcService.statutVal(idBC));
        assertEquals("fini", daService.statutVal(idDa));
        assertThrows(IllegalStateException.class, () -> creerBL(idBC, 1, jean)); // BC soldé

        // 7. Facture 1 (BR1, accepté 3) : quantité erronée refusée, doublon refusé, calculs HT/TVA/TTC
        Forms.FactureForm ff1Erreur = factureForm(idBR1, 10, 2, new BigDecimal("5280000"));
        assertThrows(IllegalArgumentException.class, () -> factureService.createFacture(ff1Erreur, lala));
        Integer idFac1 = factureService.createFacture(factureForm(idBR1, 10, 3, prixUnitaire), lala);
        Facture fac1 = factureService.get(idFac1);
        assertEquals("impayee", lookup.valFactureStatut(fac1.getIdStatut()));
        assertTrue(fac1.getValideeFinance());
        BigDecimal ht1 = prixUnitaire.multiply(BigDecimal.valueOf(3));
        assertEquals(0, ht1.compareTo(fac1.getMontantHT()));
        assertEquals(0, ht1.multiply(new BigDecimal("0.20")).compareTo(fac1.getMontantTVA()));
        assertEquals(0, ht1.multiply(new BigDecimal("1.20")).compareTo(fac1.getMontantTTC()));
        // Déjà facturé : nouvelle facture sur le même BR refusée
        assertThrows(IllegalArgumentException.class,
                () -> factureService.createFacture(factureForm(idBR1, 10, 3, prixUnitaire), lala));

        // 8. Paiements partiels puis solde de la facture 1
        Integer idPay1 = creerPaiement(idFac1, new BigDecimal("8000000"), 3, lala);
        assertEquals("partiellement_payee", lookup.valFactureStatut(factureRepo.findById(idFac1).orElseThrow().getIdStatut()));
        BigDecimal reste1 = fac1.getMontantTTC().subtract(new BigDecimal("8000000"));
        creerPaiement(idFac1, reste1, 4, lala);
        assertEquals("payee", lookup.valFactureStatut(factureRepo.findById(idFac1).orElseThrow().getIdStatut()));
        // Paiement sur facture soldée refusé
        assertThrows(IllegalStateException.class, () -> creerPaiement(idFac1, new BigDecimal("1"), 1, lala));

        // 9. Facture 2 (BR2) : écart de prix hors tolérance (10 % > 2 %) => bloquée
        BigDecimal prixFaux = prixUnitaire.multiply(new BigDecimal("1.10"));
        Integer idFac2 = factureService.createFacture(factureForm(idBR2, 10, 3, prixFaux), lala);
        Facture fac2 = factureService.get(idFac2);
        assertEquals("bloquee", lookup.valFactureStatut(fac2.getIdStatut()));
        assertFalse(fac2.getValideeFinance());
        assertNotNull(fac2.getMotifException());
        // Paiement impossible sur facture bloquée
        assertThrows(IllegalStateException.class, () -> creerPaiement(idFac2, new BigDecimal("1000000"), 3, lala));
        // Exception finance : motif obligatoire puis validation
        assertThrows(IllegalArgumentException.class, () -> factureService.autoriserException(idFac2, lala, " "));
        factureService.autoriserException(idFac2, lala, "Erreur de tarif fournisseur confirmée");
        Facture fac2Debloquee = factureService.get(idFac2);
        assertEquals("impayee", lookup.valFactureStatut(fac2Debloquee.getIdStatut()));
        assertTrue(fac2Debloquee.getValideeFinance());
        // Paiement supérieur au reste refusé, puis paiement partiel accepté
        assertThrows(IllegalArgumentException.class,
                () -> creerPaiement(idFac2, fac2Debloquee.getMontantTTC().add(new BigDecimal("1000")), 3, lala));
        creerPaiement(idFac2, new BigDecimal("5000000"), 5, lala);
        assertEquals("partiellement_payee", lookup.valFactureStatut(factureRepo.findById(idFac2).orElseThrow().getIdStatut()));
    }

    @Test
    void daDirectionAutoApprouveeJusquAuBonDeCommande() {
        Utilisateur hery = u(1), jean = u(3), toky = u(2), lala = u(4);
        Integer idDa = daService.createDA(daForm("DIRECTION-AUTO", ligneArticle(10, 10)), hery);
        assertEquals("validee", daService.statutVal(idDa));
        assertTrue(approbationService.steps(idDa).isEmpty());

        String msgStock = daService.verifierStock(idDa, jean);
        assertTrue(msgStock.contains("livrée"));
        assertEquals("validee", daService.statutVal(idDa));

        daService.addDeliveryPriority(idDa, hery, 10);
        daService.addPricePriority(idDa, lala, new BigDecimal("30000000"), 30);
        Integer pf1 = creerProforma(idDa, 1, 6, "4700000", 8, 30, toky);
        Integer pf2 = creerProforma(idDa, 2, 6, "4800000", 6, 45, toky);
        Integer pf3 = creerProforma(idDa, 3, 6, "4650000", 12, 60, toky);
        List<OffreScore> offres = proformaService.suggererMeilleureOffre(idDa);
        Integer idRecommande = offres.stream().filter(OffreScore::isRecommande).findFirst().orElseThrow().getProforma().getId();

        proformaService.sendChoice(idDa, idRecommande, toky, "");
        assertEquals("approuvee", daService.statutVal(idDa));

        String ref = "DA-" + String.format("%06d", idDa);
        assertTrue(notificationService.lister(toky).stream()
                .anyMatch(n -> "DA_APPROUVEE".equals(n.getType()) && ref.equals(n.getReference())));

        Proforma pfChoisi = proformaService.get(idRecommande);
        BigDecimal prixUnitaire = pfChoisi.getId().equals(pf2) ? new BigDecimal("4800000")
                : (pfChoisi.getId().equals(pf1) ? new BigDecimal("4700000") : new BigDecimal("4650000"));
        Integer idBC = creerBC(idDa, pfChoisi.getId(), pfChoisi.getIdFournisseur(), prixUnitaire, toky);
        assertNotNull(idBC);
        assertEquals("en_attente", bcService.statutVal(idBC));
    }

    private Integer creerBC(Integer idDa, Integer idProforma, Integer idFournisseur, BigDecimal prix, Utilisateur achat) {
        Forms.BcForm f = new Forms.BcForm();
        f.setIdDemandeAchat(idDa); f.setIdProforma(idProforma); f.setIdFournisseur(idFournisseur);
        f.setDate(LocalDate.now());
        Forms.LignePrix l = new Forms.LignePrix();
        l.setIdArticle(10); l.setQuantite(6); l.setPrix(prix);
        f.setLignes(List.of(l));
        return bcService.createBC(f, achat);
    }

    private Integer creerBL(Integer idBC, int quantite, Utilisateur magasinier) {
        Forms.BlForm f = new Forms.BlForm();
        f.setIdBC(idBC); f.setDate(LocalDate.now());
        Forms.LigneQte l = new Forms.LigneQte();
        l.setIdArticle(10); l.setQuantite(quantite);
        f.setLignes(List.of(l));
        return blService.createBL(f, magasinier);
    }

    private Integer creerBR(Integer idBC, Integer idBL, int recue, int acceptee, Utilisateur magasinier) {
        Forms.BrForm f = new Forms.BrForm();
        f.setIdBC(idBC); f.setIdBL(idBL); f.setDate(LocalDate.now());
        Forms.LigneBr l = new Forms.LigneBr();
        l.setIdArticle(10); l.setQuantiteRecue(recue); l.setQuantiteAcceptee(acceptee);
        f.setLignes(List.of(l));
        return brService.createBR(f, magasinier);
    }

    private Forms.FactureForm factureForm(Integer idBR, Integer idArticle, int qte, BigDecimal prix) {
        Forms.FactureForm f = new Forms.FactureForm();
        f.setIdBR(idBR); f.setDate(LocalDate.now());
        Forms.LigneFacture l = new Forms.LigneFacture();
        l.setIdArticle(idArticle); l.setQuantite(qte); l.setPrixUnitaire(prix);
        f.setLignes(List.of(l));
        return f;
    }

    private Integer creerPaiement(Integer idFacture, BigDecimal montant, int idType, Utilisateur finance) {
        Forms.PaiementForm f = new Forms.PaiementForm();
        f.setIdFacture(idFacture); f.setMontant(montant); f.setIdTypePaiement(idType); f.setDate(LocalDate.now());
        return paiementService.createPaiement(f, finance);
    }

    @Test
    void stockSuffisantClotureDirectementLaDaSansAchat() {
        Utilisateur tiana = u(6), solofo = u(5), jean = u(3);
        // Article 11 (écran) : 2 unités disponibles en stock, prix catalogue connu
        Integer idDa = daService.createDA(daForm("SCENARIO-STOCK", ligneArticle(11, 2)), tiana);
        assertEquals("creee", daService.statutVal(idDa));
        daService.validationHierarchique(idDa, solofo, true, "OK");
        String msg = daService.verifierStock(idDa, jean);
        assertTrue(msg.contains("fini"));
        assertEquals("fini", daService.statutVal(idDa));
        assertEquals(2, daService.details(idDa).get(0).getQuantiteLivree());
        assertTrue(bcRepo.findByIdDemandeAchatOrderByIdDesc(idDa).isEmpty());
    }

    @Test
    void produitsHorsCatalogueComplementRejetEtFusion() {
        Utilisateur tiana = u(6), toky = u(2);

        // Rejet d'un produit candidat après demande de complément
        Forms.LigneDa ln = new Forms.LigneDa();
        ln.setTypeLigne("NOUVEAU_PRODUIT"); ln.setDesignation("Produit à rejeter"); ln.setQuantite(1);
        Integer idDa = daService.createDA(daForm("SCENARIO-REJET", ln), tiana);
        assertEquals("en_validation_achat", daService.statutVal(idDa));
        DemandeAchatDetail dNouveau = daService.details(idDa).get(0);
        ProduitCandidat cand = candidatService.parDetail(dNouveau.getId());
        assertNotNull(cand);

        validationAchatService.demanderComplement(idDa, cand.getId(), "Préciser la référence", toky);
        assertEquals("a_completer", daService.statutVal(idDa));
        assertEquals("A_COMPLETER", candidatRepo.findById(cand.getId()).orElseThrow().getStatut());

        Forms.CompleterForm cf = new Forms.CompleterForm();
        Forms.LigneCandidat lc = new Forms.LigneCandidat();
        lc.setIdCandidat(cand.getId()); lc.setIdDetail(dNouveau.getId());
        lc.setDesignation("Produit à rejeter"); lc.setDescription("Description complétée");
        lc.setIdCategorie(1); lc.setUnite("pièce"); lc.setQuantite(1);
        cf.setCandidats(List.of(lc));
        validationAchatService.completerCandidats(idDa, cf, tiana);
        assertEquals("en_validation_achat", daService.statutVal(idDa));
        assertEquals("EN_ATTENTE", candidatRepo.findById(cand.getId()).orElseThrow().getStatut());

        validationAchatService.rejeterCandidat(idDa, cand.getId(), "Produit non conforme à la politique", toky);
        assertEquals("rejetee", daService.statutVal(idDa));
        assertTrue(daService.details(idDa).isEmpty());

        // Fusion d'un produit saisi librement avec un article existant (anti-doublon)
        long nbArticles = articleRepo.count();
        Forms.LigneDa lm = new Forms.LigneDa();
        lm.setTypeLigne("NOUVEAU_PRODUIT"); lm.setDesignation("Dell latitude 5540"); lm.setQuantite(1);
        Integer idDa2 = daService.createDA(daForm("SCENARIO-FUSION", lm), tiana);
        ProduitCandidat cand2 = candidatService.parDetail(daService.details(idDa2).get(0).getId());
        validationAchatService.validerCandidat(idDa2, cand2.getId(), null, null, null, null, null,
                new BigDecimal("4800000"), 10, "Fusion avec l'article existant", toky);
        assertEquals("validee_achat", daService.statutVal(idDa2));
        assertEquals("FUSIONNE", candidatRepo.findById(cand2.getId()).orElseThrow().getStatut());
        assertEquals(10, daService.details(idDa2).get(0).getIdArticle());
        assertEquals(nbArticles, articleRepo.count()); // aucun doublon créé
    }

    @Test
    void retourCompletLigneStatutRetourneEtAvoirFournisseur() {
        Utilisateur jean = u(3), lala = u(4);
        // BC-000003 (DA-000002) en attente : 2 écrans de type article 16 (vidéoprojecteur) commandés
        Forms.BlForm blf = new Forms.BlForm();
        blf.setIdBC(3); blf.setDate(LocalDate.now());
        Forms.LigneQte lq = new Forms.LigneQte();
        lq.setIdArticle(16); lq.setQuantite(2);
        blf.setLignes(List.of(lq));
        Integer idBL = blService.createBL(blf, jean);

        Forms.BrForm brf = new Forms.BrForm();
        brf.setIdBC(3); brf.setIdBL(idBL); brf.setDate(LocalDate.now());
        Forms.LigneBr lb = new Forms.LigneBr();
        lb.setIdArticle(16); lb.setQuantiteRecue(2); lb.setQuantiteAcceptee(1);
        brf.setLignes(List.of(lb));
        Integer idBR = brService.createBR(brf, jean);
        BonDeReceptionDetail detail = brService.details(idBR).get(0);
        assertEquals(1, detail.getQuantiteRefusee());

        // Retour du refusé (1) -> ligne non totalement retournée
        Integer idRet1 = brService.createBonDeRetour(detail.getId(), 1, "Article abîmé", LocalDate.now(), jean);
        assertEquals("recu", lookup.valReceptionStatut(brService.getDetail(detail.getId()).getIdStatut()));

        // Facture sur la partie acceptée (1)
        Integer idFac = factureService.createFacture(factureForm(idBR, 16, 1, new BigDecimal("1100000")), lala);
        assertEquals("impayee", lookup.valFactureStatut(factureRepo.findById(idFac).orElseThrow().getIdStatut()));

        // Retour du dernier article accepté (1) -> ligne entièrement retournée + avoir fournisseur
        Integer idRet2 = brService.createBonDeRetour(detail.getId(), 1, "Retour complet", LocalDate.now(), jean);
        assertEquals("retourne", lookup.valReceptionStatut(brService.getDetail(detail.getId()).getIdStatut()));
        List<AvoirFournisseur> avoirs = brService.avoirsDeBr(idBR);
        assertEquals(1, avoirs.size());
        assertEquals(0, new BigDecimal("1100000.00").compareTo(avoirs.get(0).getMontantHT()));
        assertEquals(0, new BigDecimal("1320000.00").compareTo(avoirs.get(0).getMontantTTC()));
        assertNotNull(idRet1); assertNotNull(idRet2);
        // Quantité retournée supérieure au restant refusée
        assertThrows(IllegalArgumentException.class,
                () -> brService.createBonDeRetour(detail.getId(), 1, "Trop", LocalDate.now(), jean));
    }

    @Test
    void controlesCreationDaProformasEtErreursMetier() {
        Utilisateur tiana = u(6), toky = u(2);
        // Article en double dans une DA
        assertThrows(IllegalArgumentException.class, () -> daService.createDA(
                daForm("SCENARIO-DOUBLE", ligneArticle(10, 1), ligneArticle(10, 2)), tiana));
        // Quantité nulle
        assertThrows(IllegalArgumentException.class, () -> daService.createDA(
                daForm("SCENARIO-QTE0", ligneArticle(10, 0)), tiana));
        // Nouveau produit avec désignation déjà existante (doublon exact)
        Forms.LigneDa dup = new Forms.LigneDa();
        dup.setTypeLigne("NOUVEAU_PRODUIT"); dup.setDesignation("ordinateur portable dell latitude 5540"); dup.setQuantite(1);
        assertThrows(IllegalArgumentException.class, () -> daService.createDA(daForm("SCENARIO-DOUBLON", dup), tiana));

        // Proforma : quantité différente du reliquat refusée ; suggestion avec moins de 3 proformas refusée
        // DA-000004 (seed) : validée, reliquats article 17 qty 3 et article 16 qty 1
        Forms.ProformaForm pfBad = new Forms.ProformaForm();
        pfBad.setIdDemandeAchat(4); pfBad.setIdFournisseur(1); pfBad.setDelaiLivraison(8); pfBad.setDelaiPaiement(30);
        Forms.LigneProforma lBad = new Forms.LigneProforma();
        lBad.setIdArticle(17); lBad.setQuantite(1); lBad.setPrix(new BigDecimal("480000"));
        pfBad.setLignes(List.of(lBad));
        assertThrows(IllegalArgumentException.class, () -> proformaService.createProforma(pfBad, toky));
        assertThrows(IllegalStateException.class, () -> proformaService.suggererMeilleureOffre(4));

        // Vérification du stock sur une DA non validée refusée
        Integer idDa = daService.createDA(daForm("SCENARIO-STATUT", ligneArticle(10, 1)), tiana);
        assertThrows(IllegalStateException.class, () -> daService.verifierStock(idDa, u(3)));
        // Paiement sur facture inexistante
        Forms.PaiementForm pp = new Forms.PaiementForm();
        pp.setIdFacture(99999); pp.setMontant(new BigDecimal("100")); pp.setIdTypePaiement(1); pp.setDate(LocalDate.now());
        assertThrows(IllegalArgumentException.class, () -> paiementService.createPaiement(pp, u(4)));
    }
}
