package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BonReceptionService {

    private final BonDeReceptionRepository brRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final ReceptionStatutRepository receptionStatutRepo;
    private final AvoirFournisseurRepository avoirRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final BonDeCommandeStatutRepository bcStatutRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeLivraisonDetailRepository blDetailRepo;
    private final DemandeAchatRepository daRepo;
    private final HistoriqueStatutDaRepository histStatutRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final FactureRepository factureRepo;
    private final TvaRepository tvaRepo;
    private final StockService stockService;
    private final TypeStockRepository typeStockRepo;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public BonReceptionService(BonDeReceptionRepository brRepo, BonDeReceptionDetailRepository brDetailRepo,
                               BonDeRetourRepository retourRepo, ReceptionStatutRepository receptionStatutRepo,
                               AvoirFournisseurRepository avoirRepo,
                               BonDeCommandeRepository bcRepo, BonDeCommandeDetailRepository bcDetailRepo,
                               BonDeCommandeStatutRepository bcStatutRepo, BonDeLivraisonRepository blRepo,
                               BonDeLivraisonDetailRepository blDetailRepo, DemandeAchatRepository daRepo,
                               HistoriqueStatutDaRepository histStatutRepo,
                               DemandeAchatStatutRepository daStatutRepo, FactureRepository factureRepo,
                               TvaRepository tvaRepo, StockService stockService,
                               TypeStockRepository typeStockRepo, LookupService lookup,
                               AuditService auditService, NotificationService notificationService) {
        this.brRepo = brRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.receptionStatutRepo = receptionStatutRepo;
        this.avoirRepo = avoirRepo;
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.bcStatutRepo = bcStatutRepo;
        this.blRepo = blRepo;
        this.blDetailRepo = blDetailRepo;
        this.daRepo = daRepo;
        this.histStatutRepo = histStatutRepo;
        this.daStatutRepo = daStatutRepo;
        this.factureRepo = factureRepo;
        this.tvaRepo = tvaRepo;
        this.stockService = stockService;
        this.typeStockRepo = typeStockRepo;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public BonDeReception get(Integer id) {
        return brRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Bon de réception introuvable."));
    }

    public List<BonDeReceptionDetail> details(Integer idBR) {
        return brDetailRepo.findByIdBR(idBR);
    }

    public BonDeReceptionDetail getDetail(Integer idDetail) {
        return brDetailRepo.findById(idDetail).orElseThrow(() -> new IllegalArgumentException("Ligne de réception introuvable."));
    }

    public List<BonDeRetour> retours(Integer idBRDetail) {
        return retourRepo.findByIdBRDetailOrderByDateDescIdDesc(idBRDetail);
    }

    public List<AvoirFournisseur> avoirsDeBr(Integer idBR) {
        List<AvoirFournisseur> res = new ArrayList<>();
        for (BonDeReceptionDetail d : details(idBR)) {
            for (BonDeRetour r : retourRepo.findByIdBRDetailOrderByDateDescIdDesc(d.getId())) {
                avoirRepo.findByIdBonDeRetour(r.getId()).ifPresent(res::add);
            }
        }
        return res;
    }

    private String statutDaVal(Integer idDa) {
        return histStatutRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
    }

    private void addHistoriqueDa(Integer idDa, String statutVal, String motif) {
        DemandeAchatStatut st = daStatutRepo.findByVal(statutVal)
                .orElseThrow(() -> new IllegalStateException("Statut DA inconnu : " + statutVal));
        HistoriqueStatutDa h = new HistoriqueStatutDa();
        h.setIdDemandeAchat(idDa);
        h.setIdStatut(st.getId());
        h.setDate(LocalDateTime.now());
        h.setMotif(motif);
        histStatutRepo.save(h);
    }

    @Transactional
    public Integer createBR(Forms.BrForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"magasinier".equals(role) && !"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le magasinier (ou le service achat) peut saisir une réception.");
        }
        if (form.getIdBC() == null || form.getIdBL() == null) {
            throw new IllegalArgumentException("Bon de commande et bon de livraison obligatoires.");
        }
        BonDeCommande bc = bcRepo.findById(form.getIdBC())
                .orElseThrow(() -> new IllegalArgumentException("Bon de commande introuvable."));
        BonDeLivraison bl = blRepo.findById(form.getIdBL())
                .orElseThrow(() -> new IllegalArgumentException("Bon de livraison introuvable."));
        if (!Objects.equals(bl.getIdBC(), bc.getId())) {
            throw new IllegalArgumentException("Le bon de livraison n'appartient pas à ce bon de commande.");
        }
        if (!brRepo.findByIdBLOrderByDateDescIdDesc(bl.getId()).isEmpty()) {
            throw new IllegalStateException("Ce bon de livraison a déjà fait l'objet d'une réception (pas de double entrée en stock).");
        }
        Map<Integer, BonDeLivraisonDetail> blDetails = new LinkedHashMap<>();
        for (BonDeLivraisonDetail d : blDetailRepo.findByIdBL(bl.getId())) {
            blDetails.put(d.getIdArticle(), d);
        }
        if (blDetails.isEmpty()) throw new IllegalStateException("Le bon de livraison ne contient aucun article.");

        List<Forms.LigneBr> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getIdArticle() != null && l.getQuantiteRecue() != null && l.getQuantiteRecue() > 0)
                .toList();
        if (lignes.isEmpty()) throw new IllegalArgumentException("La réception doit contenir au moins une ligne reçue.");

        TypeStock dispo = typeStockRepo.findByVal("disponible").orElseThrow();
        TypeStock quarantaine = typeStockRepo.findByVal("quarantaine").orElseThrow();
        ReceptionStatut statutRecu = lookupReceptionStatut("recu");

        BonDeReception br = new BonDeReception();
        br.setIdBC(bc.getId());
        br.setIdBL(bl.getId());
        br.setDate(form.getDate() != null ? form.getDate() : LocalDate.now());
        brRepo.save(br);

        Set<Integer> vus = new HashSet<>();
        boolean hasRefused = false;
        for (Forms.LigneBr l : lignes) {
            if (!vus.add(l.getIdArticle())) throw new IllegalArgumentException("Article en double dans la réception.");
            BonDeLivraisonDetail blDet = blDetails.get(l.getIdArticle());
            if (blDet == null) {
                throw new IllegalArgumentException("L'article « " + lookup.nomArticle(l.getIdArticle())
                        + " » est absent du bon de livraison.");
            }
            BonDeCommandeDetail bcDet = bcDetailRepo.findByIdBCAndIdArticle(bc.getId(), l.getIdArticle()).orElse(null);
            if (bcDet == null) {
                throw new IllegalArgumentException("Article reçu différent du BC : faire un bon de retour.");
            }
            if (l.getQuantiteRecue() > blDet.getQuantite()) {
                throw new IllegalArgumentException("Quantité reçue (" + l.getQuantiteRecue()
                        + ") supérieure à la quantité livrée sur le BL (" + blDet.getQuantite()
                        + ") pour « " + lookup.nomArticle(l.getIdArticle()) + " ».");
            }
            int acceptee = l.getQuantiteAcceptee() == null ? 0 : l.getQuantiteAcceptee();
            if (acceptee < 0 || acceptee > l.getQuantiteRecue()) {
                throw new IllegalArgumentException("La quantité acceptée doit être comprise entre 0 et la quantité reçue pour « "
                        + lookup.nomArticle(l.getIdArticle()) + " ».");
            }
            int refusee = l.getQuantiteRecue() - acceptee;
            if (refusee > 0) hasRefused = true;
            // Contrôle du cumul accepté sur le BC : les quantités refusées (quarantaine) ne consomment pas
            // le reliquat accepté ; un remplacement pour un article refusé est donc autorisé.
            int accepteNetHorsBr = 0;
            for (BonDeReception autre : brRepo.findByIdBCOrderByDateDescIdDesc(bc.getId())) {
                if (autre.getId().equals(br.getId())) continue;
                Optional<BonDeReceptionDetail> od = brDetailRepo.findByIdBRAndIdArticle(autre.getId(), l.getIdArticle());
                if (od.isPresent()) {
                    BonDeReceptionDetail ad = od.get();
                    int retours = retourRepo.findByIdBRDetailOrderByDateDescIdDesc(ad.getId()).stream()
                            .mapToInt(BonDeRetour::getQuantite).sum();
                    int retoursSurAcceptes = Math.max(0, retours - ad.getQuantiteRefusee());
                    accepteNetHorsBr += Math.max(0, ad.getQuantiteAcceptee() - retoursSurAcceptes);
                }
            }
            if (accepteNetHorsBr + acceptee > bcDet.getQuantite()) {
                throw new IllegalArgumentException("Cumul accepté supérieur à la quantité commandée pour « "
                        + lookup.nomArticle(l.getIdArticle()) + " » (commandé : " + bcDet.getQuantite()
                        + ", déjà accepté : " + accepteNetHorsBr + ", accepté sur cette réception : " + acceptee + ").");
            }

            BonDeReceptionDetail d = new BonDeReceptionDetail();
            d.setIdBR(br.getId());
            d.setIdArticle(l.getIdArticle());
            d.setQuantite(l.getQuantiteRecue());
            d.setQuantiteAcceptee(acceptee);
            d.setQuantiteRefusee(refusee);
            d.setIdStatut(statutRecu.getId());
            brDetailRepo.save(d);

            String numBr = String.format("%06d", br.getId());
            String numBc = String.format("%06d", bc.getId());
            String numBl = String.format("%06d", bl.getId());
            if (acceptee > 0) {
                stockService.mouvementStock(l.getIdArticle(), dispo.getId(), "entree", acceptee,
                        "Réception BR-" + numBr + " (BC-" + numBc + ", BL-" + numBl + ") : article accepté -> disponible",
                        LocalDateTime.now());
            }
            if (refusee > 0) {
                stockService.mouvementStock(l.getIdArticle(), quarantaine.getId(), "entree", refusee,
                        "Réception BR-" + numBr + " : article refusé -> quarantaine", LocalDateTime.now());
            }
        }
        recalculerStatutBC(bc.getId(), user);
        String refBr = "BR-" + String.format("%06d", br.getId());
        StringBuilder detailStr = new StringBuilder("BC-" + String.format("%06d", bc.getId())
                + " / BL-" + String.format("%06d", bl.getId()) + " : ");
        for (BonDeReceptionDetail d : brDetailRepo.findByIdBR(br.getId())) {
            detailStr.append(lookup.nomArticle(d.getIdArticle())).append(" reçu ").append(d.getQuantite())
                    .append(" dont accepté ").append(d.getQuantiteAcceptee())
                    .append(" et refusé ").append(d.getQuantiteRefusee()).append(" ; ");
        }
        auditService.log(user, "CREATION_BR", "BonDeReception", br.getId(), refBr,
                "Réception " + refBr, null, "recu", detailStr.toString());
        DemandeAchat daNotif = daRepo.findById(bc.getIdDemandeAchat()).orElse(null);
        if (daNotif != null) {
            notificationService.notifierEmploye(daNotif.getIdEmploye(), "RECEPTION_ENREGISTREE",
                    "Réception enregistrée sur DA-" + String.format("%06d", daNotif.getId()),
                    detailStr.toString(), "/da/" + daNotif.getId(), refBr);
        }
        notificationService.notifierRoles(java.util.List.of("achat"), "RECEPTION_ENREGISTREE",
                "Réception " + refBr + " enregistrée", detailStr.toString(), "/br/" + br.getId(), refBr);
        if (hasRefused) {
            notificationService.notifierRoles(java.util.List.of("magasinier", "achat"), "QUARANTAINE",
                    "Articles refusés en quarantaine sur " + refBr,
                    "Un bon de retour est nécessaire pour les articles refusés.", "/br/" + br.getId(), refBr);
        }
        return br.getId();
    }

    private ReceptionStatut lookupReceptionStatut(String val) {
        return receptionStatutRepo.findByVal(val)
                .orElseThrow(() -> new IllegalStateException("Statut de réception inconnu : " + val));
    }

    /**
     * Recalcule le statut d'un BC : en_attente / partiellement_recu / solde.
     * Un BC soldé clôture la DA associée (historique 'fini') s'il n'est pas déjà fini/rejeté.
     */
    @Transactional
    public void recalculerStatutBC(Integer idBC, Utilisateur user) {
        BonDeCommande bc = bcRepo.findById(idBC).orElseThrow();
        List<BonDeCommandeDetail> bcDetails = bcDetailRepo.findByIdBC(idBC);
        boolean tousSoldes = true;
        boolean mouvement = false;
        for (BonDeCommandeDetail bcd : bcDetails) {
            int accepteNet = 0;
            boolean recuUnJour = false;
            for (BonDeReception br : brRepo.findByIdBCOrderByDateDescIdDesc(idBC)) {
                Optional<BonDeReceptionDetail> od = brDetailRepo.findByIdBRAndIdArticle(br.getId(), bcd.getIdArticle());
                if (od.isPresent()) {
                    BonDeReceptionDetail d = od.get();
                    recuUnJour = true;
                    int retours = retourRepo.findByIdBRDetailOrderByDateDescIdDesc(d.getId()).stream()
                            .mapToInt(BonDeRetour::getQuantite).sum();
                    int retoursSurAcceptes = Math.max(0, retours - d.getQuantiteRefusee());
                    accepteNet += Math.max(0, d.getQuantiteAcceptee() - retoursSurAcceptes);
                }
            }
            if (recuUnJour) mouvement = true;
            int reste = bcd.getQuantite() - accepteNet;
            if (reste > 0) tousSoldes = false;
        }
        String nouvelleVal = tousSoldes ? "solde" : (mouvement ? "partiellement_recu" : "en_attente");
        BonDeCommandeStatut nouveauStatut = bcStatutRepo.findByVal(nouvelleVal).orElseThrow();
        String ancienneVal = lookup.valBcStatut(bc.getIdStatut());
        bc.setIdStatut(nouveauStatut.getId());
        bcRepo.save(bc);
        if (!nouvelleVal.equals(ancienneVal)) {
            String refBc = "BC-" + String.format("%06d", idBC);
            auditService.log(user, "CHANGEMENT_STATUT_BC", "BonDeCommande", idBC, refBc,
                    "Statut du bon de commande " + refBc, ancienneVal, nouvelleVal,
                    "Recalcul automatique après réception / retour");
        }
        if ("solde".equals(nouvelleVal) && !"solde".equals(ancienneVal)) {
            String stDa = statutDaVal(bc.getIdDemandeAchat());
            if (!"fini".equals(stDa) && !"rejetee".equals(stDa)) {
                addHistoriqueDa(bc.getIdDemandeAchat(), "fini",
                        "BC-" + String.format("%06d", idBC) + " soldé et réception complète");
                String refDa = "DA-" + String.format("%06d", bc.getIdDemandeAchat());
                auditService.log(user, "CLOTURE_DA", "DemandeAchat", bc.getIdDemandeAchat(), refDa,
                        "Clôture de " + refDa, stDa, "fini",
                        "BC-" + String.format("%06d", idBC) + " soldé et réception complète");
                daRepo.findById(bc.getIdDemandeAchat()).ifPresent(da -> notificationService.notifierEmploye(
                        da.getIdEmploye(), "DA_CLOTUREE", "Demande " + refDa + " clôturée",
                        "BC-" + String.format("%06d", idBC) + " soldé et réception complète : toutes les quantités commandées sont reçues.",
                        "/da/" + da.getId(), refDa));
            }
        }
    }

    @Transactional
    public Integer createBonDeRetour(Integer idBRDetail, Integer quantite, String motif, LocalDate date, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"magasinier".equals(role) && !"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le magasinier (ou le service achat) peut enregistrer un bon de retour.");
        }
        if (quantite == null || quantite <= 0) {
            throw new IllegalArgumentException("La quantité retournée doit être strictement positive.");
        }
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif du retour est obligatoire.");
        BonDeReceptionDetail detail = getDetail(idBRDetail);
        int dejaRetourne = retourRepo.findByIdBRDetailOrderByDateDescIdDesc(idBRDetail).stream()
                .mapToInt(BonDeRetour::getQuantite).sum();
        int nonRetournee = detail.getQuantite() - dejaRetourne;
        if (quantite > nonRetournee) {
            throw new IllegalArgumentException("Quantité retournée (" + quantite
                    + ") supérieure à la quantité reçue non encore retournée (" + nonRetournee + ").");
        }
        BonDeRetour retour = new BonDeRetour();
        retour.setIdBRDetail(idBRDetail);
        retour.setDate(date != null ? date : LocalDate.now());
        retour.setQuantite(quantite);
        retour.setMotif(motif.trim());
        retourRepo.save(retour);

        TypeStock dispo = typeStockRepo.findByVal("disponible").orElseThrow();
        TypeStock quarantaine = typeStockRepo.findByVal("quarantaine").orElseThrow();
        int quarantaineRestante = Math.max(0, detail.getQuantiteRefusee() - dejaRetourne);
        int qteQuarantaine = Math.min(quantite, quarantaineRestante);
        int qteDisponible = quantite - qteQuarantaine;
        BonDeReception br = get(detail.getIdBR());
        String numBr = String.format("%06d", br.getId());
        if (qteQuarantaine > 0) {
            stockService.mouvementStock(detail.getIdArticle(), quarantaine.getId(), "sortie", qteQuarantaine,
                    "Bon de retour BR-" + numBr + " : retour fournisseur depuis la quarantaine", LocalDateTime.now());
        }
        if (qteDisponible > 0) {
            stockService.mouvementStock(detail.getIdArticle(), dispo.getId(), "sortie", qteDisponible,
                    "Bon de retour BR-" + numBr + " : retour fournisseur depuis le stock disponible", LocalDateTime.now());
        }
        if (dejaRetourne + quantite >= detail.getQuantite()) {
            detail.setIdStatut(lookupReceptionStatut("retourne").getId());
            brDetailRepo.save(detail);
        }

        // Avoir fournisseur si la réception a déjà donné lieu à une facture
        boolean dejaFacture = !factureRepo.findByIdBROrderByIdDesc(br.getId()).isEmpty();
        if (dejaFacture) {
            BonDeCommandeDetail bcDetail = bcDetailRepo.findByIdBCAndIdArticle(br.getIdBC(), detail.getIdArticle()).orElse(null);
            BigDecimal prix = bcDetail != null ? bcDetail.getPrix() : BigDecimal.ZERO;
            BigDecimal taux = tvaRepo.findFirstByOrderByIdAsc()
                    .map(t -> { try { return new BigDecimal(t.getVal().replace("%", "").trim()); } catch (Exception e) { return new BigDecimal("20"); } })
                    .orElse(new BigDecimal("20"));
            BigDecimal ht = prix.multiply(BigDecimal.valueOf(quantite)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal tva = ht.multiply(taux).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            AvoirFournisseur avoir = new AvoirFournisseur();
            avoir.setIdBonDeRetour(retour.getId());
            avoir.setNumero("AV" + String.format("%06d", avoirRepo.count() + 1));
            avoir.setDate(retour.getDate());
            avoir.setMontantHT(ht);
            avoir.setMontantTVA(tva);
            avoir.setMontantTTC(ht.add(tva));
            avoir.setMotif("Avoir fournisseur sur retour : " + motif.trim());
            avoirRepo.save(avoir);
        }
        recalculerStatutBC(br.getIdBC(), user);
        String refRt = "RT-" + String.format("%06d", retour.getId());
        auditService.log(user, "CREATION_BON_RETOUR", "BonDeRetour", retour.getId(), refRt,
                "Bon de retour " + refRt + " (BR-" + numBr + ")", null, (dejaRetourne + quantite >= detail.getQuantite() ? "retourne" : "retourne partiel"),
                "Article " + lookup.nomArticle(detail.getIdArticle()) + " x" + quantite + " ; motif : " + motif.trim()
                        + (dejaFacture ? " ; avoir fournisseur généré" : ""));
        notificationService.notifierRoles(java.util.List.of("achat", "finance"), "BON_RETOUR",
                "Bon de retour " + refRt + " enregistré",
                "Article " + lookup.nomArticle(detail.getIdArticle()) + " x" + quantite + " retourné (BR-" + numBr + ").",
                "/br/" + detail.getIdBR(), refRt);
        if (dejaFacture) {
            notificationService.notifierRoles(java.util.List.of("finance"), "AVOIR_FOURNISSEUR",
                    "Avoir fournisseur généré sur " + refRt,
                    "Un avoir fournisseur a été généré pour le retour d'article déjà facturé.",
                    "/br/" + detail.getIdBR(), refRt);
        }
        return retour.getId();
    }

    public Page<BonDeReception> rechercher(String q, Integer idBC, int page, int size) {
        List<BonDeReception> all = new ArrayList<>(brRepo.findAll());
        all.sort(Comparator.comparing(BonDeReception::getId).reversed());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<BonDeReception> filtered = all.stream().filter(b -> {
            if (idBC != null && !Objects.equals(b.getIdBC(), idBC)) return false;
            if (!query.isEmpty()) {
                String hay = ("br-" + String.format("%06d", b.getId()) + " bc-" + String.format("%06d", b.getIdBC())
                        + " bl-" + String.format("%06d", b.getIdBL()) + " " + b.getDate()).toLowerCase();
                if (!hay.contains(query)) return false;
            }
            return true;
        }).toList();
        int safeSize = size <= 0 ? 10 : size;
        int total = filtered.size();
        int from = Math.min(Math.max(page, 0) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return new PageImpl<>(filtered.subList(from, to), PageRequest.of(Math.max(page, 0), safeSize), total);
    }

    public List<BonDeLivraison> bonsDeLivraisonSansReception() {
        return blRepo.findAll().stream()
                .filter(bl -> brRepo.findByIdBLOrderByDateDescIdDesc(bl.getId()).isEmpty())
                .sorted(Comparator.comparing(BonDeLivraison::getId).reversed())
                .toList();
    }
}
