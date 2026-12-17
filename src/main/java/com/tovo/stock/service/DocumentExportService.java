package com.tovo.stock.service;

import com.tovo.stock.dto.ExportData;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.BonDeCommandeRepository;
import com.tovo.stock.repository.BonDeLivraisonRepository;
import com.tovo.stock.repository.BonDeReceptionRepository;
import com.tovo.stock.repository.FactureRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Construit les exports professionnels des documents métier.
 */
@Service
public class DocumentExportService {

    private final DemandeAchatService daService;
    private final ProformaService proformaService;
    private final BonCommandeService bcService;
    private final BonLivraisonService blService;
    private final BonReceptionService brService;
    private final FactureService factureService;
    private final PaiementService paiementService;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeReceptionRepository brRepo;
    private final FactureRepository factureRepo;
    private final LookupService lookup;

    public DocumentExportService(DemandeAchatService daService, ProformaService proformaService,
                                 BonCommandeService bcService, BonLivraisonService blService,
                                 BonReceptionService brService, FactureService factureService,
                                 PaiementService paiementService, BonDeCommandeRepository bcRepo,
                                 BonDeLivraisonRepository blRepo, BonDeReceptionRepository brRepo,
                                 FactureRepository factureRepo, LookupService lookup) {
        this.daService = daService;
        this.proformaService = proformaService;
        this.bcService = bcService;
        this.blService = blService;
        this.brService = brService;
        this.factureService = factureService;
        this.paiementService = paiementService;
        this.bcRepo = bcRepo;
        this.blRepo = blRepo;
        this.brRepo = brRepo;
        this.factureRepo = factureRepo;
        this.lookup = lookup;
    }

    public ExportData build(String type, Integer id) {
        return switch (type) {
            case "da" -> buildDa(id);
            case "proforma" -> buildProforma(id);
            case "bc" -> buildBc(id);
            case "bl" -> buildBl(id);
            case "br" -> buildBr(id);
            case "facture" -> buildFacture(id);
            case "paiement" -> buildPaiement(id);
            default -> throw new IllegalArgumentException("Type de document inconnu : " + type);
        };
    }

    private ExportData buildDa(Integer id) {
        DemandeAchat da = daService.get(id);
        Priorite pr = daService.getPriorite(id);
        ExportData d = new ExportData();
        d.setTitle("DEMANDE D'ACHAT");
        d.setSubtitle(lookup.num("DA-", id));
        d.setFileNamePrefix(lookup.num("DA-", id));
        d.setSheetName("Demande achat");
        d.addMeta("Numéro", lookup.num("DA-", id))
                .addMeta("Statut", daService.statutVal(id))
                .addMeta("Demandeur", lookup.nomEmploye(da.getIdEmploye()))
                .addMeta("Département", lookup.nomDepartement(da.getIdDepartement()))
                .addMeta("Date de création", lookup.formatDateTime(da.getDateCreation()))
                .addMeta("Date souhaitée", lookup.formatDate(da.getDateSouhaitee()))
                .addMeta("Centre de coût", lookup.libelleCentreCout(da.getIdCentreCout()))
                .addMeta("Montant estimé", lookup.fmtMontant(da.getMontant()))
                .addMeta("Priorité prix max", pr.getPrix() != null ? lookup.fmtMontant(pr.getPrix()) : "Non définie")
                .addMeta("Priorité délai livraison max", pr.getDelaiLivraison() != null ? pr.getDelaiLivraison() + " jour(s)" : "Non définie")
                .addMeta("Priorité délai paiement min", pr.getDelaiPaiement() != null ? pr.getDelaiPaiement() + " jour(s)" : "Non définie");
        d.setLandscape(true);
        d.getHeaders().addAll(List.of("Article / Produit", "Type", "Quantité", "Prix unitaire estimé", "Source / statut prix", "Sous-total", "Livré stock", "Reçu fournisseur accepté", "Reliquat réel"));
        for (DemandeAchatDetail det : daService.details(id)) {
            String nom = det.getIdArticle() != null ? lookup.nomArticle(det.getIdArticle()) : det.getDesignation();
            String type = "NOUVEAU_PRODUIT".equals(det.getTypeLigne()) ? "Hors catalogue" : "Catalogue";
            int recuFournisseur = lookup.quantiteAccepteeFournisseurDaArticle(id, det.getIdArticle());
            int reliquatReel = Math.max(0, det.getQuantite() - det.getQuantiteLivree() - recuFournisseur);
            d.row(nom, type, det.getQuantite(),
                    det.getPrixUnitaireEstime() != null ? lookup.fmtMontant(det.getPrixUnitaireEstime()) : "À valider",
                    lookup.libelleSourcePrix(det.getSourcePrix()) + " / " + lookup.libellePrixStatut(det.getPrixStatut()),
                    det.getMontantLigne() != null ? lookup.fmtMontant(det.getMontantLigne()) : "À valider",
                    det.getQuantiteLivree(), recuFournisseur, reliquatReel);
        }
        d.addNote("Justification : " + (da.getJustification() == null ? "-" : da.getJustification()));
        d.addNote("Ce document est généré depuis l'application SOA Achat & Stock et reflète l'état de la demande à la date d'édition.");
        return d;
    }

    private ExportData buildProforma(Integer id) {
        Proforma pf = proformaService.get(id);
        Fournisseur f = lookup.fournisseur(pf.getIdFournisseur());
        ExportData d = new ExportData();
        d.setTitle("PROFORMA FOURNISSEUR");
        d.setSubtitle(lookup.num("PF-", id));
        d.setFileNamePrefix(lookup.num("PF-", id));
        d.setSheetName("Proforma");
        d.addMeta("Numéro", lookup.num("PF-", id))
                .addMeta("Statut", lookup.valProformaStatut(pf.getIdStatut()))
                .addMeta("Demande d'achat", lookup.num("DA-", pf.getIdDemandeAchat()))
                .addMeta("Fournisseur", f != null ? f.getNom() : "-")
                .addMeta("Email fournisseur", f != null ? f.getEmail() : "-")
                .addMeta("Téléphone fournisseur", f != null ? f.getTelephone() : "-")
                .addMeta("Délai de livraison", pf.getDelaiLivraison() + " jour(s)")
                .addMeta("Délai de paiement", pf.getDelaiPaiement() + " jour(s)");
        d.getHeaders().addAll(List.of("Article", "Quantité", "Prix unitaire (Ar)", "Sous-total (Ar)"));
        for (ProformaDetail det : proformaService.details(id)) {
            d.row(lookup.nomArticle(det.getIdArticle()), det.getQuantite(),
                    lookup.fmtMontantEntier(det.getPrix()),
                    lookup.fmtMontantEntier(det.getPrix().multiply(BigDecimal.valueOf(det.getQuantite()))));
        }
        d.addTotal("Total proforma", lookup.fmtMontant(proformaService.total(pf)));
        d.addNote("Offre fournisseur dans le cadre de la demande d'achat " + lookup.num("DA-", pf.getIdDemandeAchat()) + ".");
        return d;
    }

    private ExportData buildBc(Integer id) {
        BonDeCommande bc = bcService.get(id);
        Fournisseur f = lookup.fournisseur(bc.getIdFournisseur());
        ExportData d = new ExportData();
        d.setTitle("BON DE COMMANDE");
        d.setSubtitle(lookup.num("BC-", id));
        d.setFileNamePrefix(lookup.num("BC-", id));
        d.setSheetName("Bon de commande");
        d.addMeta("Numéro", lookup.num("BC-", id))
                .addMeta("Statut", lookup.valBcStatut(bc.getIdStatut()))
                .addMeta("Date", lookup.formatDate(bc.getDate()))
                .addMeta("Demande d'achat", lookup.num("DA-", bc.getIdDemandeAchat()))
                .addMeta("Proforma choisi", lookup.num("PF-", bc.getIdProforma()))
                .addMeta("Fournisseur", f != null ? f.getNom() : "-")
                .addMeta("Email fournisseur", f != null ? f.getEmail() : "-")
                .addMeta("Téléphone fournisseur", f != null ? f.getTelephone() : "-");
        d.getHeaders().addAll(List.of("Article", "Quantité", "Prix unitaire (Ar)", "Sous-total (Ar)"));
        for (BonDeCommandeDetail det : bcService.details(id)) {
            d.row(lookup.nomArticle(det.getIdArticle()), det.getQuantite(),
                    lookup.fmtMontantEntier(det.getPrix()),
                    lookup.fmtMontantEntier(det.getPrix().multiply(BigDecimal.valueOf(det.getQuantite()))));
        }
        d.addTotal("Total bon de commande", lookup.fmtMontant(lookup.totalBC(id)));
        d.addNote("Bon de commande émis suite à la demande d'achat approuvée " + lookup.num("DA-", bc.getIdDemandeAchat())
                + " et au proforma choisi " + lookup.num("PF-", bc.getIdProforma()) + ".");
        return d;
    }

    private ExportData buildBl(Integer id) {
        BonDeLivraison bl = blService.get(id);
        BonDeCommande bc = bcService.get(bl.getIdBC());
        Fournisseur f = lookup.fournisseur(bc.getIdFournisseur());
        ExportData d = new ExportData();
        d.setTitle("BON DE LIVRAISON");
        d.setSubtitle(lookup.num("BL-", id));
        d.setFileNamePrefix(lookup.num("BL-", id));
        d.setSheetName("Bon de livraison");
        d.addMeta("Numéro", lookup.num("BL-", id))
                .addMeta("Date", lookup.formatDate(bl.getDate()))
                .addMeta("Bon de commande", lookup.num("BC-", bc.getId()))
                .addMeta("Statut BC", lookup.valBcStatut(bc.getIdStatut()))
                .addMeta("Fournisseur", f != null ? f.getNom() : "-");
        d.getHeaders().addAll(List.of("Article", "Quantité livrée"));
        int total = 0;
        for (BonDeLivraisonDetail det : blService.details(id)) {
            d.row(lookup.nomArticle(det.getIdArticle()), det.getQuantite());
            total += det.getQuantite();
        }
        d.addTotal("Total quantités livrées", String.valueOf(total));
        d.addNote("Le présent bon de livraison fait suite au bon de commande " + lookup.num("BC-", bc.getId()) + ".");
        return d;
    }

    private ExportData buildBr(Integer id) {
        BonDeReception br = brService.get(id);
        BonDeCommande bc = bcService.get(br.getIdBC());
        BonDeLivraison bl = blService.get(br.getIdBL());
        Fournisseur f = lookup.fournisseur(bc.getIdFournisseur());
        ExportData d = new ExportData();
        d.setTitle("BON DE RÉCEPTION");
        d.setSubtitle(lookup.num("BR-", id));
        d.setFileNamePrefix(lookup.num("BR-", id));
        d.setSheetName("Bon de reception");
        d.setLandscape(true);
        d.addMeta("Numéro", lookup.num("BR-", id))
                .addMeta("Date", lookup.formatDate(br.getDate()))
                .addMeta("Bon de commande", lookup.num("BC-", bc.getId()))
                .addMeta("Bon de livraison", lookup.num("BL-", bl.getId()))
                .addMeta("Fournisseur", f != null ? f.getNom() : "-")
                .addMeta("Statut BC", lookup.valBcStatut(bc.getIdStatut()));
        d.getHeaders().addAll(List.of("Article", "Quantité reçue", "Acceptée", "Refusée (quarantaine)", "Retournée", "Statut ligne"));
        int totRecue = 0, totAcc = 0, totRef = 0, totRet = 0;
        for (BonDeReceptionDetail det : brService.details(id)) {
            int ret = brService.retours(det.getId()).stream().mapToInt(BonDeRetour::getQuantite).sum();
            d.row(lookup.nomArticle(det.getIdArticle()), det.getQuantite(), det.getQuantiteAcceptee(),
                    det.getQuantiteRefusee(), ret, lookup.valReceptionStatut(det.getIdStatut()));
            totRecue += det.getQuantite();
            totAcc += det.getQuantiteAcceptee();
            totRef += det.getQuantiteRefusee();
            totRet += ret;
        }
        d.addTotal("Total reçu", String.valueOf(totRecue));
        d.addTotal("Total accepté", String.valueOf(totAcc));
        d.addTotal("Total refusé", String.valueOf(totRef));
        d.addTotal("Total retourné", String.valueOf(totRet));
        for (BonDeReceptionDetail det : brService.details(id)) {
            for (BonDeRetour r : brService.retours(det.getId())) {
                d.addNote("Retour du " + lookup.formatDate(r.getDate()) + " : " + r.getQuantite() + " x "
                        + lookup.nomArticle(det.getIdArticle()) + " — " + r.getMotif());
            }
        }
        for (AvoirFournisseur a : brService.avoirsDeBr(id)) {
            d.addNote("Avoir fournisseur " + a.getNumero() + " du " + lookup.formatDate(a.getDate())
                    + " : " + lookup.fmtMontant(a.getMontantTTC()));
        }
        d.addNote("Seule la quantité acceptée entre en stock disponible ; la quantité refusée est placée en quarantaine.");
        return d;
    }

    private ExportData buildFacture(Integer id) {
        Facture f = factureService.get(id);
        BonDeReception br = brRepo.findById(f.getIdBR()).orElse(null);
        BonDeCommande bc = br == null ? null : bcRepo.findById(br.getIdBC()).orElse(null);
        Fournisseur fournisseur = bc == null ? null : lookup.fournisseur(bc.getIdFournisseur());
        BigDecimal paye = paiementService.totalPaye(id);
        ExportData d = new ExportData();
        d.setTitle("FACTURE FOURNISSEUR");
        d.setSubtitle(f.getNumero());
        d.setFileNamePrefix(f.getNumero());
        d.setSheetName("Facture");
        d.addMeta("Numéro", f.getNumero())
                .addMeta("Date", lookup.formatDate(f.getDate()))
                .addMeta("Statut", lookup.valFactureStatut(f.getIdStatut()))
                .addMeta("Validée finance", Boolean.TRUE.equals(f.getValideeFinance()) ? "Oui" : "Non")
                .addMeta("Date validation finance", f.getDateValidation() == null ? "-" : lookup.formatDateTime(f.getDateValidation()))
                .addMeta("Fournisseur", fournisseur != null ? fournisseur.getNom() : "-")
                .addMeta("Bon de réception", lookup.num("BR-", f.getIdBR()))
                .addMeta("Bon de commande", bc != null ? lookup.num("BC-", bc.getId()) : "-")
                .addMeta("Taux de TVA", f.getTauxTVA() + " %");
        d.getHeaders().addAll(List.of("Article", "Quantité", "Prix unitaire HT (Ar)", "TVA unitaire (Ar)", "Prix unitaire TTC (Ar)", "Sous-total HT (Ar)"));
        for (FactureDetail det : factureService.details(id)) {
            d.row(lookup.nomArticle(det.getIdArticle()), det.getQuantite(),
                    lookup.fmtMontantEntier(det.getPrixHT()), lookup.fmtMontantEntier(det.getPrixTVA()),
                    lookup.fmtMontantEntier(det.getPrixTTC()),
                    lookup.fmtMontantEntier(det.getPrixHT().multiply(BigDecimal.valueOf(det.getQuantite()))));
        }
        d.addTotal("Montant HT", lookup.fmtMontant(f.getMontantHT()));
        d.addTotal("Montant TVA", lookup.fmtMontant(f.getMontantTVA()));
        d.addTotal("Montant TTC", lookup.fmtMontant(f.getMontantTTC()));
        d.addTotal("Total payé", lookup.fmtMontant(paye));
        d.addTotal("Reste à payer", lookup.fmtMontant(f.getMontantTTC().subtract(paye)));
        if (f.getMotifException() != null) d.addNote("Rapprochement / exception : " + f.getMotifException());
        for (Paiement p : factureService.paiements(id)) {
            d.addNote("Paiement " + lookup.num("PAY-", p.getId()) + " du " + lookup.formatDate(p.getDate())
                    + " : " + lookup.fmtMontant(p.getMontant()) + " (" + lookup.valTypePaiement(p.getIdTypePaiement()) + ")");
        }
        return d;
    }

    private ExportData buildPaiement(Integer id) {
        Paiement p = paiementService.get(id);
        Facture f = factureRepo.findById(p.getIdFacture()).orElseThrow();
        BigDecimal paye = paiementService.totalPaye(f.getId());
        ExportData d = new ExportData();
        d.setTitle("REÇU DE PAIEMENT");
        d.setSubtitle(lookup.num("PAY-", id));
        d.setFileNamePrefix(lookup.num("PAY-", id));
        d.setSheetName("Paiement");
        d.addMeta("Numéro", lookup.num("PAY-", id))
                .addMeta("Date", lookup.formatDate(p.getDate()))
                .addMeta("Facture", f.getNumero())
                .addMeta("Fournisseur", lookup.nomFournisseur(lookup.fournisseurDeFacture(f.getId())))
                .addMeta("Type de paiement", lookup.libelleTypePaiement(p.getIdTypePaiement()))
                .addMeta("Statut facture", lookup.valFactureStatut(f.getIdStatut()))
                .addMeta("Montant TTC facture", lookup.fmtMontant(f.getMontantTTC()))
                .addMeta("Total payé", lookup.fmtMontant(paye))
                .addMeta("Reste à payer", lookup.fmtMontant(f.getMontantTTC().subtract(paye)));
        d.getHeaders().addAll(List.of("Désignation", "Montant (Ar)"));
        d.row("Paiement " + lookup.num("PAY-", id) + " — facture " + f.getNumero(), lookup.fmtMontant(p.getMontant()));
        d.addTotal("Montant du paiement", lookup.fmtMontant(p.getMontant()));
        d.addNote("Reçu de paiement généré depuis SOA Achat & Stock.");
        return d;
    }
}
