package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class BonLivraisonService {

    private final BonDeLivraisonRepository blRepo;
    private final BonDeLivraisonDetailRepository blDetailRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public BonLivraisonService(BonDeLivraisonRepository blRepo, BonDeLivraisonDetailRepository blDetailRepo,
                               BonDeCommandeRepository bcRepo, BonDeCommandeDetailRepository bcDetailRepo,
                               BonDeReceptionRepository brRepo, BonDeReceptionDetailRepository brDetailRepo,
                               BonDeRetourRepository retourRepo, LookupService lookup,
                               AuditService auditService, NotificationService notificationService) {
        this.blRepo = blRepo;
        this.blDetailRepo = blDetailRepo;
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.brRepo = brRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public BonDeLivraison get(Integer id) {
        return blRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Bon de livraison introuvable."));
    }

    public List<BonDeLivraisonDetail> details(Integer idBL) {
        return blDetailRepo.findByIdBL(idBL);
    }

    /**
     * Reste à livrer pour un article d'un BC : commandé - reçu (BR) + retourné.
     */
    public int resteALivrer(Integer idBC, Integer idArticle) {
        BonDeCommandeDetail bcDetail = bcDetailRepo.findByIdBCAndIdArticle(idBC, idArticle)
                .orElseThrow(() -> new IllegalArgumentException("Article absent du bon de commande."));
        int accepteNet = 0;
        for (BonDeReception br : brRepo.findByIdBCOrderByDateDescIdDesc(idBC)) {
            Optional<BonDeReceptionDetail> od = brDetailRepo.findByIdBRAndIdArticle(br.getId(), idArticle);
            if (od.isPresent()) {
                BonDeReceptionDetail d = od.get();
                int retours = retourRepo.findByIdBRDetailOrderByDateDescIdDesc(d.getId()).stream()
                        .mapToInt(BonDeRetour::getQuantite).sum();
                int retoursSurAcceptes = Math.max(0, retours - d.getQuantiteRefusee());
                accepteNet += Math.max(0, d.getQuantiteAcceptee() - retoursSurAcceptes);
            }
        }
        return Math.max(0, bcDetail.getQuantite() - accepteNet);
    }

    @Transactional
    public Integer createBL(Forms.BlForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"magasinier".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat ou le magasinier peut saisir un bon de livraison.");
        }
        if (form.getIdBC() == null) throw new IllegalArgumentException("Bon de commande obligatoire.");
        BonDeCommande bc = bcRepo.findById(form.getIdBC())
                .orElseThrow(() -> new IllegalArgumentException("Bon de commande introuvable."));
        if ("solde".equals(lookup.valBcStatut(bc.getIdStatut()))) {
            throw new IllegalStateException("Ce bon de commande est déjà soldé.");
        }
        List<Forms.LigneQte> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getIdArticle() != null && l.getQuantite() != null && l.getQuantite() > 0)
                .toList();
        if (lignes.isEmpty()) throw new IllegalArgumentException("Le bon de livraison doit contenir au moins une ligne.");
        Set<Integer> vus = new HashSet<>();
        for (Forms.LigneQte l : lignes) {
            if (!vus.add(l.getIdArticle())) throw new IllegalArgumentException("Article en double dans le BL.");
            BonDeCommandeDetail bcDetail = bcDetailRepo.findByIdBCAndIdArticle(bc.getId(), l.getIdArticle())
                    .orElseThrow(() -> new IllegalArgumentException("Article « " + lookup.nomArticle(l.getIdArticle())
                            + " » absent du bon de commande BC-" + String.format("%06d", bc.getId()) + "."));
            int reste = resteALivrer(bc.getId(), l.getIdArticle());
            if (l.getQuantite() > reste) {
                throw new IllegalArgumentException("Quantité livrée (" + l.getQuantite() + ") supérieure au reste à livrer ("
                        + reste + ") pour « " + lookup.nomArticle(l.getIdArticle()) + " ».");
            }
        }
        BonDeLivraison bl = new BonDeLivraison();
        bl.setIdBC(bc.getId());
        bl.setDate(form.getDate() != null ? form.getDate() : LocalDate.now());
        blRepo.save(bl);
        for (Forms.LigneQte l : lignes) {
            BonDeLivraisonDetail d = new BonDeLivraisonDetail();
            d.setIdBL(bl.getId());
            d.setIdArticle(l.getIdArticle());
            d.setQuantite(l.getQuantite());
            blDetailRepo.save(d);
        }
        String ref = "BL-" + String.format("%06d", bl.getId());
        String lignesTxt = lignes.stream().map(l -> lookup.nomArticle(l.getIdArticle()) + " x" + l.getQuantite())
                .reduce((a, b) -> a + ", " + b).orElse("");
        auditService.log(user, "CREATION_BL", "BonDeLivraison", bl.getId(), ref,
                "Création du bon de livraison " + ref, null, "cree",
                "BC-" + String.format("%06d", bc.getId()) + " : " + lignesTxt);
        notificationService.notifierRoles(java.util.List.of("magasinier"), "BL_A_RECEPTIONNER",
                "Bon de livraison " + ref + " à réceptionner",
                "BC-" + String.format("%06d", bc.getId()) + " : " + lignesTxt,
                "/br/form?blId=" + bl.getId(), ref);
        return bl.getId();
    }

    public Page<BonDeLivraison> rechercher(String q, Integer idBC, int page, int size) {
        List<BonDeLivraison> all = new ArrayList<>(blRepo.findAll());
        all.sort(Comparator.comparing(BonDeLivraison::getId).reversed());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<BonDeLivraison> filtered = all.stream().filter(b -> {
            if (idBC != null && !Objects.equals(b.getIdBC(), idBC)) return false;
            if (!query.isEmpty()) {
                String hay = ("bl-" + String.format("%06d", b.getId()) + " bc-" + String.format("%06d", b.getIdBC())
                        + " " + b.getDate()).toLowerCase();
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
}
