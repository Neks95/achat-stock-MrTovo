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
public class FactureService {

    private final FactureRepository factureRepo;
    private final FactureDetailRepository factureDetailRepo;
    private final FactureStatutRepository factureStatutRepo;
    private final TvaRepository tvaRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final PaiementRepository paiementRepo;
    private final ApprobationService approbationService;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public FactureService(FactureRepository factureRepo, FactureDetailRepository factureDetailRepo,
                          FactureStatutRepository factureStatutRepo, TvaRepository tvaRepo,
                          BonDeReceptionRepository brRepo, BonDeReceptionDetailRepository brDetailRepo,
                          BonDeRetourRepository retourRepo, BonDeCommandeRepository bcRepo,
                          BonDeCommandeDetailRepository bcDetailRepo, PaiementRepository paiementRepo,
                          ApprobationService approbationService, LookupService lookup,
                          AuditService auditService, NotificationService notificationService) {
        this.factureRepo = factureRepo;
        this.factureDetailRepo = factureDetailRepo;
        this.factureStatutRepo = factureStatutRepo;
        this.tvaRepo = tvaRepo;
        this.brRepo = brRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.paiementRepo = paiementRepo;
        this.approbationService = approbationService;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public Facture get(Integer id) {
        return factureRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Facture introuvable."));
    }

    public List<FactureDetail> details(Integer idFacture) {
        return factureDetailRepo.findByIdFacture(idFacture);
    }

    public List<Paiement> paiements(Integer idFacture) {
        return paiementRepo.findByIdFactureOrderByDateAscIdAsc(idFacture);
    }

    public int totalRetoursDetail(Integer idBRDetail) {
        return retourRepo.findByIdBRDetailOrderByDateDescIdDesc(idBRDetail).stream()
                .mapToInt(BonDeRetour::getQuantite).sum();
    }

    /**
     * Quantité facturable d'une ligne de réception :
     * acceptée - (retours au-delà de la quantité refusée, donc portant sur des articles acceptés).
     */
    public int quantiteFacturable(BonDeReceptionDetail d) {
        int retours = totalRetoursDetail(d.getId());
        int retoursSurAcceptes = Math.max(0, retours - d.getQuantiteRefusee());
        return Math.max(0, d.getQuantiteAcceptee() - retoursSurAcceptes);
    }

    public int quantiteDejaFacturee(Integer idBR, Integer idArticle) {
        int total = 0;
        for (Facture f : factureRepo.findByIdBROrderByIdDesc(idBR)) {
            for (FactureDetail fd : factureDetailRepo.findByIdFacture(f.getId())) {
                if (Objects.equals(fd.getIdArticle(), idArticle)) total += fd.getQuantite();
            }
        }
        return total;
    }

    public int facturableRestante(BonDeReceptionDetail d) {
        return Math.max(0, quantiteFacturable(d) - quantiteDejaFacturee(d.getIdBR(), d.getIdArticle()));
    }

    public BigDecimal tauxTva() {
        return tvaRepo.findFirstByOrderByIdAsc().map(t -> {
            try {
                return new BigDecimal(t.getVal().replace("%", "").replace(",", ".").trim());
            } catch (Exception e) {
                return new BigDecimal("20");
            }
        }).orElse(new BigDecimal("20"));
    }

    public BigDecimal prixBC(Integer idBR, Integer idArticle) {
        BonDeReception br = brRepo.findById(idBR).orElse(null);
        if (br == null) return null;
        return bcDetailRepo.findByIdBCAndIdArticle(br.getIdBC(), idArticle)
                .map(BonDeCommandeDetail::getPrix).orElse(null);
    }

    private String genererNumero() {
        int max = 666;
        for (Facture f : factureRepo.findAll()) {
            String n = f.getNumero();
            if (n != null && n.toUpperCase().startsWith("FAC")) {
                try {
                    int v = Integer.parseInt(n.substring(3).trim());
                    if (v > max) max = v;
                } catch (Exception ignored) { }
            }
        }
        int next = max + 1;
        String num = String.format("FAC%06d", next);
        while (factureRepo.existsByNumero(num)) {
            next++;
            num = String.format("FAC%06d", next);
        }
        return num;
    }

    /**
     * Création d'une facture avec rapprochement à trois pièces (BC / réception acceptée / facture).
     * - Quantité facturable = acceptée - déjà facturée (contrôle des doublons).
     * - Écart de prix ou de quantité au-delà des tolérances configurées => facture bloquée.
     * - Sinon facture validée (statut impayee), en attente de règlement.
     */
    @Transactional
    public Integer createFacture(Forms.FactureForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"finance".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat ou la finance peut saisir une facture.");
        }
        if (form.getIdBR() == null) throw new IllegalArgumentException("Bon de réception obligatoire.");
        BonDeReception br = brRepo.findById(form.getIdBR())
                .orElseThrow(() -> new IllegalArgumentException("Bon de réception introuvable."));
        BonDeCommande bc = bcRepo.findById(br.getIdBC())
                .orElseThrow(() -> new IllegalStateException("Bon de commande introuvable pour ce BR."));
        List<BonDeReceptionDetail> brDetails = brDetailRepo.findByIdBR(br.getId());
        Map<Integer, BonDeReceptionDetail> brByArticle = new LinkedHashMap<>();
        for (BonDeReceptionDetail d : brDetails) brByArticle.put(d.getIdArticle(), d);

        // Contrôle : article reçu différent du BC => faire un bon de retour
        for (BonDeReceptionDetail d : brDetails) {
            if (bcDetailRepo.findByIdBCAndIdArticle(bc.getId(), d.getIdArticle()).isEmpty()
                    && quantiteFacturable(d) > 0) {
                throw new IllegalStateException("Article « " + lookup.nomArticle(d.getIdArticle())
                        + " » reçu différent du bon de commande : faire un bon de retour.");
            }
        }

        List<Forms.LigneFacture> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getIdArticle() != null)
                .toList();
        if (lignes.isEmpty()) throw new IllegalArgumentException("La facture doit contenir au moins une ligne.");

        Set<Integer> vus = new HashSet<>();
        Map<Integer, Forms.LigneFacture> ligneByArticle = new LinkedHashMap<>();
        for (Forms.LigneFacture l : lignes) {
            if (!vus.add(l.getIdArticle())) throw new IllegalArgumentException("Article en double dans la facture.");
            BonDeReceptionDetail d = brByArticle.get(l.getIdArticle());
            if (d == null) {
                throw new IllegalArgumentException("L'article « " + lookup.nomArticle(l.getIdArticle())
                        + " » n'appartient pas à ce bon de réception.");
            }
            int restante = facturableRestante(d);
            if (l.getQuantite() == null || l.getQuantite() <= 0) {
                throw new IllegalArgumentException("La quantité facturée doit être strictement positive.");
            }
            if (l.getQuantite() != restante) {
                throw new IllegalArgumentException("Quantité facturable pour « " + lookup.nomArticle(l.getIdArticle())
                        + " » : " + restante + " (quantité saisie : " + l.getQuantite() + ").");
            }
            if (l.getPrixUnitaire() == null || l.getPrixUnitaire().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Le prix unitaire doit être strictement positif.");
            }
            ligneByArticle.put(l.getIdArticle(), l);
        }
        for (BonDeReceptionDetail d : brDetails) {
            int restante = facturableRestante(d);
            if (restante > 0 && !ligneByArticle.containsKey(d.getIdArticle())) {
                throw new IllegalArgumentException("La ligne « " + lookup.nomArticle(d.getIdArticle())
                        + " » doit être facturée pour sa quantité facturable restante (" + restante + ").");
            }
        }

        BigDecimal tolPrix = approbationService.getTolerance("tolerance_prix_pct", new BigDecimal("2"));
        BigDecimal tolQte = approbationService.getTolerance("tolerance_quantite_pct", BigDecimal.ZERO);
        List<String> blocages = new ArrayList<>();

        BigDecimal taux = tauxTva();
        BigDecimal montantHT = BigDecimal.ZERO;
        BigDecimal montantTVA = BigDecimal.ZERO;
        BigDecimal montantTTC = BigDecimal.ZERO;
        List<FactureDetail> details = new ArrayList<>();

        for (Forms.LigneFacture l : ligneByArticle.values()) {
            BonDeReceptionDetail brDet = brByArticle.get(l.getIdArticle());
            BonDeCommandeDetail bcDet = bcDetailRepo.findByIdBCAndIdArticle(bc.getId(), l.getIdArticle())
                    .orElseThrow(() -> new IllegalStateException("Article absent du BC."));
            String artNom = lookup.nomArticle(l.getIdArticle());
            // 3-way match prix : facture vs BC avec tolérance
            BigDecimal bcPrix = bcDet.getPrix();
            BigDecimal ecartPrixPct = bcPrix.signum() == 0 ? BigDecimal.ZERO
                    : l.getPrixUnitaire().subtract(bcPrix).abs()
                    .multiply(new BigDecimal("100"))
                    .divide(bcPrix, 4, RoundingMode.HALF_UP);
            if (ecartPrixPct.compareTo(tolPrix) > 0) {
                blocages.add("Prix " + artNom + " : facture " + l.getPrixUnitaire().toPlainString()
                        + " vs BC " + bcPrix.toPlainString() + " (écart " + ecartPrixPct.setScale(2, RoundingMode.HALF_UP)
                        + "% > tolérance " + tolPrix.toPlainString() + "%)");
            }
            // 3-way match quantité : accepté net vs commandé avec tolérance
            int accepteNet = quantiteFacturable(brDet);
            if (bcDet.getQuantite() > 0) {
                BigDecimal depassement = new BigDecimal(accepteNet - bcDet.getQuantite())
                        .multiply(new BigDecimal("100"))
                        .divide(new BigDecimal(bcDet.getQuantite()), 4, RoundingMode.HALF_UP);
                if (depassement.compareTo(tolQte) > 0) {
                    blocages.add("Quantité " + artNom + " : acceptée " + accepteNet + " vs commandée "
                            + bcDet.getQuantite() + " (dépassement " + depassement.setScale(2, RoundingMode.HALF_UP)
                            + "% > tolérance " + tolQte.toPlainString() + "%)");
                }
            }
            BigDecimal puHT = l.getPrixUnitaire().setScale(2, RoundingMode.HALF_UP);
            BigDecimal puTVA = puHT.multiply(taux).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal puTTC = puHT.add(puTVA);
            BigDecimal qte = BigDecimal.valueOf(l.getQuantite());
            montantHT = montantHT.add(puHT.multiply(qte));
            montantTVA = montantTVA.add(puTVA.multiply(qte));
            montantTTC = montantTTC.add(puTTC.multiply(qte));
            FactureDetail fd = new FactureDetail();
            fd.setIdArticle(l.getIdArticle());
            fd.setQuantite(l.getQuantite());
            fd.setPrixHT(puHT);
            fd.setPrixTVA(puTVA);
            fd.setPrixTTC(puTTC);
            details.add(fd);
        }
        montantHT = montantHT.setScale(2, RoundingMode.HALF_UP);
        montantTVA = montantTVA.setScale(2, RoundingMode.HALF_UP);
        montantTTC = montantHT.add(montantTVA);

        boolean bloquee = !blocages.isEmpty();
        FactureStatut statut = factureStatutRepo.findByVal(bloquee ? "bloquee" : "impayee")
                .orElseThrow(() -> new IllegalStateException("Statut de facture introuvable."));
        Facture f = new Facture();
        f.setIdBR(br.getId());
        f.setNumero(genererNumero());
        f.setDate(form.getDate() != null ? form.getDate() : LocalDate.now());
        f.setIdStatut(statut.getId());
        f.setMontantHT(montantHT);
        f.setMontantTVA(montantTVA);
        f.setMontantTTC(montantTTC);
        f.setTauxTVA(taux);
        if (bloquee) {
            String motif = String.join(" | ", blocages);
            if (motif.length() > 500) motif = motif.substring(0, 497) + "...";
            f.setValideeFinance(false);
            f.setMotifException(motif);
            f.setIdValideurFinance(null);
            f.setDateValidation(null);
        } else {
            f.setValideeFinance(true);
            f.setMotifException(null);
            f.setIdValideurFinance(user.getIdEmployee());
            f.setDateValidation(LocalDateTime.now());
        }
        factureRepo.save(f);
        for (FactureDetail fd : details) {
            fd.setIdFacture(f.getId());
            factureDetailRepo.save(fd);
        }
        String etat = bloquee ? "bloquee" : "impayee";
        String detailsAudit = bloquee ? f.getMotifException()
                : "HT " + montantHT.toPlainString() + " Ar ; TVA " + montantTVA.toPlainString()
                + " Ar ; TTC " + montantTTC.toPlainString() + " Ar ; rapprochement conforme";
        auditService.log(user, "CREATION_FACTURE", "Facture", f.getId(), f.getNumero(),
                "Création de la facture " + f.getNumero(), null, etat,
                "BR-" + String.format("%06d", br.getId()) + " ; " + detailsAudit);
        if (bloquee) {
            notificationService.notifierRoles(java.util.List.of("finance", "achat"), "FACTURE_BLOQUEE",
                    "Facture " + f.getNumero() + " bloquée",
                    f.getMotifException(), "/facture/" + f.getId(), f.getNumero());
        } else {
            notificationService.notifierRoles(java.util.List.of("finance"), "FACTURE_A_PAYER",
                    "Facture " + f.getNumero() + " validée à payer",
                    "Montant TTC : " + montantTTC.toPlainString() + " Ar ; rapprochement à trois pièces conforme.",
                    "/facture/" + f.getId(), f.getNumero());
        }
        return f.getId();
    }

    @Transactional
    public void autoriserException(Integer idFacture, Utilisateur user, String motif) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"finance".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seule la finance peut autoriser une exception motivée.");
        }
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de l'exception est obligatoire.");
        Facture f = get(idFacture);
        if ("payee".equals(lookup.valFactureStatut(f.getIdStatut()))) {
            throw new IllegalStateException("Cette facture est déjà payée.");
        }
        if (Boolean.TRUE.equals(f.getValideeFinance()) && !"bloquee".equals(lookup.valFactureStatut(f.getIdStatut()))) {
            throw new IllegalStateException("Cette facture est déjà validée par la finance.");
        }
        String ancien = f.getMotifException() == null ? "" : f.getMotifException() + " | ";
        String texte = ancien + "Exception autorisée : " + motif.trim();
        if (texte.length() > 500) texte = texte.substring(0, 497) + "...";
        f.setMotifException(texte);
        f.setValideeFinance(true);
        f.setIdStatut(factureStatutRepo.findByVal("impayee").orElseThrow().getId());
        f.setIdValideurFinance(user.getIdEmployee());
        f.setDateValidation(LocalDateTime.now());
        factureRepo.save(f);
        auditService.log(user, "AUTORISATION_EXCEPTION", "Facture", f.getId(), f.getNumero(),
                "Autorisation d'exception motivée pour la facture " + f.getNumero(),
                "bloquee / non validée", "impayee / validée finance", "Motif : " + motif.trim());
        notificationService.notifierRoles(java.util.List.of("achat"), "EXCEPTION_FACTURE",
                "Exception autorisée pour la facture " + f.getNumero(),
                "Motif : " + motif.trim(), "/facture/" + f.getId(), f.getNumero());
    }

    public Page<Facture> rechercher(String q, Integer statutId, Integer fournisseurId, int page, int size) {
        List<Facture> all = new ArrayList<>(factureRepo.findAllByOrderByDateDescIdDesc());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<Facture> filtered = all.stream().filter(f -> {
            if (statutId != null && !Objects.equals(f.getIdStatut(), statutId)) return false;
            if (fournisseurId != null) {
                BonDeReception br = brRepo.findById(f.getIdBR()).orElse(null);
                if (br == null) return false;
                BonDeCommande bc = bcRepo.findById(br.getIdBC()).orElse(null);
                if (bc == null || !Objects.equals(bc.getIdFournisseur(), fournisseurId)) return false;
            }
            if (!query.isEmpty()) {
                String hay = (f.getNumero() + " br-" + String.format("%06d", f.getIdBR()) + " "
                        + f.getDate() + " " + lookup.valFactureStatut(f.getIdStatut())).toLowerCase();
                if (brRepo.findById(f.getIdBR()).isPresent()) {
                    BonDeReception br = brRepo.findById(f.getIdBR()).get();
                    hay += " " + lookup.nomFournisseur(bcRepo.findById(br.getIdBC()).map(BonDeCommande::getIdFournisseur).orElse(null));
                }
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

    public List<BonDeReception> brsFacturables() {
        List<BonDeReception> res = new ArrayList<>();
        for (BonDeReception br : brRepo.findAll()) {
            boolean ok = brDetailRepo.findByIdBR(br.getId()).stream().anyMatch(d -> facturableRestante(d) > 0);
            if (ok) res.add(br);
        }
        res.sort(Comparator.comparing(BonDeReception::getId).reversed());
        return res;
    }
}
