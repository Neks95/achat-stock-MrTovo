package com.tovo.stock.service;

import com.tovo.stock.dto.ExportData;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.BonDeReceptionRepository;
import com.tovo.stock.repository.MvtStockRepository;
import com.tovo.stock.repository.StockRepository;
import com.tovo.stock.repository.TypeStockRepository;
import com.tovo.stock.repository.BonDeReceptionDetailRepository;
import com.tovo.stock.repository.BonDeRetourRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Prépare les jeux de données des listes (en respectant les mêmes filtres que les pages).
 */
@Service
public class DataExportService {

    private final DemandeAchatService daService;
    private final ProformaService proformaService;
    private final BonCommandeService bcService;
    private final BonLivraisonService blService;
    private final BonReceptionService brService;
    private final FactureService factureService;
    private final PaiementService paiementService;
    private final StockService stockService;
    private final AuditService auditService;
    private final StockRepository stockRepo;
    private final TypeStockRepository typeStockRepo;
    private final MvtStockRepository mvtRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final LookupService lookup;

    public DataExportService(DemandeAchatService daService, ProformaService proformaService,
                             BonCommandeService bcService, BonLivraisonService blService,
                             BonReceptionService brService, FactureService factureService,
                             PaiementService paiementService, StockService stockService, AuditService auditService,
                             StockRepository stockRepo, TypeStockRepository typeStockRepo,
                             MvtStockRepository mvtRepo, BonDeReceptionRepository brRepo,
                             BonDeReceptionDetailRepository brDetailRepo, BonDeRetourRepository retourRepo,
                             LookupService lookup) {
        this.daService = daService;
        this.proformaService = proformaService;
        this.bcService = bcService;
        this.blService = blService;
        this.brService = brService;
        this.factureService = factureService;
        this.paiementService = paiementService;
        this.stockService = stockService;
        this.auditService = auditService;
        this.stockRepo = stockRepo;
        this.typeStockRepo = typeStockRepo;
        this.mvtRepo = mvtRepo;
        this.brRepo = brRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.lookup = lookup;
    }

    private String p(Map<String, String> params, String key) {
        String v = params.get(key);
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    private Integer pInt(Map<String, String> params, String key) {
        String v = p(params, key);
        if (v == null) return null;
        try { return Integer.valueOf(v); } catch (NumberFormatException e) { return null; }
    }

    private LocalDate pDate(Map<String, String> params, String key) {
        String v = p(params, key);
        if (v == null) return null;
        try { return LocalDate.parse(v); } catch (DateTimeParseException e) { return null; }
    }

    public ExportData buildList(String type, Map<String, String> params) {
        return switch (type) {
            case "da" -> exportDa(params);
            case "proforma" -> exportProforma(params);
            case "bc" -> exportBc(params);
            case "bl" -> exportBl(params);
            case "br" -> exportBr(params);
            case "facture" -> exportFacture(params);
            case "paiement" -> exportPaiement(params);
            case "stock" -> exportStock(params);
            case "mouvements" -> exportMouvements(params);
            case "audit" -> exportAudit(params);
            default -> throw new IllegalArgumentException("Type d'export inconnu : " + type);
        };
    }

    private void finish(ExportData data) {
        data.setLandscape(data.getHeaders().size() > 6);
    }

    private ExportData exportDa(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des demandes d'achat");
        d.setFileNamePrefix("demandes_achat");
        d.setSheetName("Demandes achat");
        List<DemandeAchat> list = daService.rechercher(p(params, "q"), pInt(params, "statutId"),
                pInt(params, "departementId"), 0, 100000).getContent();
        d.setSubtitle("Demandes d'achat — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° DA", "Date création", "Date souhaitée", "Demandeur", "Département",
                "Centre de coût", "Montant estimé (Ar)", "Statut", "Justification"));
        for (DemandeAchat da : list) {
            d.row(lookup.num("DA-", da.getId()), lookup.formatDateTime(da.getDateCreation()),
                    lookup.formatDate(da.getDateSouhaitee()), lookup.nomEmploye(da.getIdEmploye()),
                    lookup.nomDepartement(da.getIdDepartement()), lookup.libelleCentreCout(da.getIdCentreCout()),
                    lookup.fmtMontantEntier(da.getMontant()), lookup.statutActuelDaVal(da.getId()),
                    da.getJustification());
        }
        finish(d);
        return d;
    }

    private ExportData exportProforma(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des proformas fournisseurs");
        d.setFileNamePrefix("proformas");
        d.setSheetName("Proformas");
        List<Proforma> list = proformaService.rechercher(p(params, "q"), pInt(params, "statutId"),
                pInt(params, "daId"), pInt(params, "fournisseurId"), 0, 100000).getContent();
        d.setSubtitle("Proformas fournisseurs — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° PF", "Demande d'achat", "Fournisseur", "Délai livraison (j)",
                "Délai paiement (j)", "Total (Ar)", "Statut"));
        for (Proforma pf : list) {
            d.row(lookup.num("PF-", pf.getId()), lookup.num("DA-", pf.getIdDemandeAchat()),
                    lookup.nomFournisseur(pf.getIdFournisseur()), pf.getDelaiLivraison(), pf.getDelaiPaiement(),
                    lookup.fmtMontantEntier(proformaService.total(pf)), lookup.valProformaStatut(pf.getIdStatut()));
        }
        finish(d);
        return d;
    }

    private ExportData exportBc(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des bons de commande");
        d.setFileNamePrefix("bons_commande");
        d.setSheetName("Bons de commande");
        List<BonDeCommande> list = bcService.rechercher(p(params, "q"), pInt(params, "statutId"),
                pInt(params, "fournisseurId"), 0, 100000).getContent();
        d.setSubtitle("Bons de commande — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° BC", "Date", "Demande d'achat", "Fournisseur", "Total (Ar)", "Statut"));
        for (BonDeCommande bc : list) {
            d.row(lookup.num("BC-", bc.getId()), lookup.formatDate(bc.getDate()),
                    lookup.num("DA-", bc.getIdDemandeAchat()), lookup.nomFournisseur(bc.getIdFournisseur()),
                    lookup.fmtMontantEntier(lookup.totalBC(bc.getId())), lookup.valBcStatut(bc.getIdStatut()));
        }
        finish(d);
        return d;
    }

    private ExportData exportBl(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des bons de livraison");
        d.setFileNamePrefix("bons_livraison");
        d.setSheetName("Bons de livraison");
        List<BonDeLivraison> list = blService.rechercher(p(params, "q"), pInt(params, "bcId"), 0, 100000).getContent();
        d.setSubtitle("Bons de livraison — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° BL", "Date", "N° BC", "Fournisseur", "Statut BC", "Total quantités livrées"));
        for (BonDeLivraison bl : list) {
            int totalQte = blService.details(bl.getId()).stream().mapToInt(BonDeLivraisonDetail::getQuantite).sum();
            d.row(lookup.num("BL-", bl.getId()), lookup.formatDate(bl.getDate()), lookup.num("BC-", bl.getIdBC()),
                    lookup.nomFournisseur(lookup.fournisseurDeBc(bl.getIdBC())),
                    lookup.valBcStatut(lookup.numBcStatutId(bl.getIdBC())), totalQte);
        }
        finish(d);
        return d;
    }

    private ExportData exportBr(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des bons de réception");
        d.setFileNamePrefix("bons_reception");
        d.setSheetName("Bons de reception");
        List<BonDeReception> list = brService.rechercher(p(params, "q"), pInt(params, "bcId"), 0, 100000).getContent();
        d.setSubtitle("Bons de réception — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° BR", "Date", "N° BC", "N° BL", "Fournisseur", "Quantité reçue",
                "Acceptée", "Refusée (quarantaine)"));
        for (BonDeReception br : list) {
            List<BonDeReceptionDetail> details = brService.details(br.getId());
            int recue = details.stream().mapToInt(BonDeReceptionDetail::getQuantite).sum();
            int acceptee = details.stream().mapToInt(BonDeReceptionDetail::getQuantiteAcceptee).sum();
            int refusee = details.stream().mapToInt(BonDeReceptionDetail::getQuantiteRefusee).sum();
            d.row(lookup.num("BR-", br.getId()), lookup.formatDate(br.getDate()), lookup.num("BC-", br.getIdBC()),
                    lookup.num("BL-", br.getIdBL()), lookup.nomFournisseur(lookup.fournisseurDeBr(br.getId())),
                    recue, acceptee, refusee);
        }
        finish(d);
        return d;
    }

    private ExportData exportFacture(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des factures fournisseurs");
        d.setFileNamePrefix("factures");
        d.setSheetName("Factures");
        List<Facture> list = factureService.rechercher(p(params, "q"), pInt(params, "statutId"),
                pInt(params, "fournisseurId"), 0, 100000).getContent();
        d.setSubtitle("Factures fournisseurs — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° Facture", "Date", "N° BR", "Fournisseur", "Montant HT (Ar)",
                "Montant TVA (Ar)", "Montant TTC (Ar)", "Statut", "Validée finance", "Total payé (Ar)", "Reste à payer (Ar)"));
        for (Facture f : list) {
            BigDecimal paye = paiementService.totalPaye(f.getId());
            d.row(f.getNumero(), lookup.formatDate(f.getDate()), lookup.num("BR-", f.getIdBR()),
                    lookup.nomFournisseur(lookup.fournisseurDeFacture(f.getId())),
                    lookup.fmtMontantEntier(f.getMontantHT()), lookup.fmtMontantEntier(f.getMontantTVA()),
                    lookup.fmtMontantEntier(f.getMontantTTC()), lookup.valFactureStatut(f.getIdStatut()),
                    Boolean.TRUE.equals(f.getValideeFinance()) ? "Oui" : "Non",
                    lookup.fmtMontantEntier(paye), lookup.fmtMontantEntier(f.getMontantTTC().subtract(paye)));
        }
        finish(d);
        return d;
    }

    private ExportData exportPaiement(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Liste des paiements fournisseurs");
        d.setFileNamePrefix("paiements");
        d.setSheetName("Paiements");
        List<Paiement> list = paiementService.rechercher(p(params, "q"), pInt(params, "factureId"),
                pInt(params, "typeId"), 0, 100000).getContent();
        d.setSubtitle("Paiements — " + list.size() + " résultat(s)");
        d.getHeaders().addAll(List.of("N° Paiement", "Date", "Facture", "Type de paiement", "Montant (Ar)"));
        for (Paiement p : list) {
            d.row(lookup.num("PAY-", p.getId()), lookup.formatDate(p.getDate()),
                    lookup.numeroFacture(p.getIdFacture()), lookup.valTypePaiement(p.getIdTypePaiement()),
                    lookup.fmtMontantEntier(p.getMontant()));
        }
        finish(d);
        return d;
    }

    private ExportData exportStock(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("État du stock");
        d.setFileNamePrefix("etat_stock");
        d.setSheetName("Stock");
        String q = p(params, "q");
        Integer typeStockId = pInt(params, "typeStockId");
        List<Stock> stocks = stockService.rechercherStocks(q, typeStockId);
        d.setSubtitle("Stock par article et type — " + stocks.size() + " ligne(s)");
        d.getHeaders().addAll(List.of("Article", "Type de stock", "Quantité"));
        for (Stock s : stocks) {
            d.row(lookup.nomArticle(s.getIdArticle()), lookup.valTypeStock(s.getIdTypeStock()), s.getNbre());
        }
        finish(d);
        return d;
    }

    private ExportData exportMouvements(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Journal des mouvements de stock");
        d.setFileNamePrefix("mouvements_stock");
        d.setSheetName("Mouvements stock");
        List<MvtStock> mvts = stockService.rechercherMouvements(p(params, "q"), pInt(params, "typeStockId"),
                pInt(params, "typeMvtId"), pDate(params, "dateDebut"), pDate(params, "dateFin"));
        d.setSubtitle("Mouvements de stock — " + mvts.size() + " mouvement(s)");
        d.getHeaders().addAll(List.of("Date", "Type", "Article", "Type de stock", "Quantité", "Motif"));
        for (MvtStock m : mvts) {
            d.row(lookup.formatDateTime(m.getDate()), lookup.valTypeMvt(m.getIdTypeMvt()),
                    lookup.nomArticle(m.getIdArticle()), lookup.valTypeStock(m.getIdTypeStock()), m.getNbre(), m.getMotif());
        }
        finish(d);
        return d;
    }

    private ExportData exportAudit(Map<String, String> params) {
        ExportData d = new ExportData();
        d.setTitle("Journal d'audit — Historique global");
        d.setFileNamePrefix("journal_audit");
        d.setSheetName("Journal audit");
        List<AuditLog> list = auditService.rechercher(p(params, "q"), p(params, "action"), p(params, "entite"),
                pInt(params, "idUtilisateur"), pDate(params, "dateDebut"), pDate(params, "dateFin"), 0, 100000).getContent();
        d.setSubtitle("Journal d'audit — " + list.size() + " événement(s)");
        d.getHeaders().addAll(List.of("Date / heure", "Utilisateur", "Rôle", "Action", "Entité", "Référence",
                "Libellé", "État avant", "État après", "Détails"));
        for (AuditLog a : list) {
            String utilisateur = a.getIdEmploye() != null ? lookup.nomEmploye(a.getIdEmploye())
                    : (a.getIdUtilisateur() == null ? "Anonyme / Système" : lookup.emailUtilisateur(a.getIdUtilisateur()));
            d.row(lookup.formatDateTime(a.getDateAction()), utilisateur, a.getRoleVal(), a.getAction(), a.getEntite(),
                    a.getReference(), a.getLibelle(), a.getEtatAvant(), a.getEtatApres(), a.getDetails());
        }
        finish(d);
        d.setLandscape(true);
        return d;
    }
}
