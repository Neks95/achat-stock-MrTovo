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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BonCommandeService {

    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final BonDeCommandeStatutRepository bcStatutRepo;
    private final DemandeAchatRepository daRepo;
    private final ProformaRepository proformaRepo;
    private final ProformaDetailRepository proformaDetailRepo;
    private final FournisseurRepository fournisseurRepo;
    private final HistoriqueStatutDaRepository histStatutRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public BonCommandeService(BonDeCommandeRepository bcRepo, BonDeCommandeDetailRepository bcDetailRepo,
                              BonDeCommandeStatutRepository bcStatutRepo, DemandeAchatRepository daRepo,
                              ProformaRepository proformaRepo, ProformaDetailRepository proformaDetailRepo,
                              FournisseurRepository fournisseurRepo, HistoriqueStatutDaRepository histStatutRepo,
                              DemandeAchatStatutRepository daStatutRepo, LookupService lookup,
                              AuditService auditService, NotificationService notificationService) {
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.bcStatutRepo = bcStatutRepo;
        this.daRepo = daRepo;
        this.proformaRepo = proformaRepo;
        this.proformaDetailRepo = proformaDetailRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.histStatutRepo = histStatutRepo;
        this.daStatutRepo = daStatutRepo;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public BonDeCommande get(Integer id) {
        return bcRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Bon de commande introuvable."));
    }

    public List<BonDeCommandeDetail> details(Integer idBC) {
        return bcDetailRepo.findByIdBC(idBC);
    }

    public String statutVal(Integer idBC) {
        return lookup.valBcStatut(get(idBC).getIdStatut());
    }

    public String statutDa(Integer idDa) {
        return histStatutRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
    }

    @Transactional
    public Integer createBC(Forms.BcForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat peut créer des bons de commande.");
        }
        if (form.getIdDemandeAchat() == null) throw new IllegalArgumentException("Demande d'achat obligatoire.");
        DemandeAchat da = daRepo.findById(form.getIdDemandeAchat())
                .orElseThrow(() -> new IllegalArgumentException("Demande d'achat introuvable."));
        if (!"approuvee".equals(statutDa(da.getId()))) {
            throw new IllegalStateException("Impossible de créer un bon de commande : la DA n'est pas approuvée (statut : "
                    + statutDa(da.getId()) + ").");
        }
        if (form.getIdProforma() == null) throw new IllegalArgumentException("Proforma choisi obligatoire.");
        Proforma proforma = proformaRepo.findById(form.getIdProforma())
                .orElseThrow(() -> new IllegalArgumentException("Proforma introuvable."));
        if (!Objects.equals(proforma.getIdDemandeAchat(), da.getId())) {
            throw new IllegalArgumentException("Le proforma n'appartient pas à cette DA.");
        }
        if (!"choisi".equals(lookup.valProformaStatut(proforma.getIdStatut()))) {
            throw new IllegalStateException("Seul le proforma choisi peut servir à créer le bon de commande.");
        }
        if (bcRepo.findByIdProforma(proforma.getId()).isPresent()) {
            throw new IllegalStateException("Un bon de commande existe déjà pour ce proforma.");
        }
        Integer idFournisseur = form.getIdFournisseur() != null ? form.getIdFournisseur() : proforma.getIdFournisseur();
        if (!fournisseurRepo.existsById(idFournisseur)) throw new IllegalArgumentException("Fournisseur introuvable.");
        if (!Objects.equals(idFournisseur, proforma.getIdFournisseur())) {
            throw new IllegalArgumentException("Le fournisseur doit correspondre à celui du proforma choisi.");
        }
        List<Forms.LignePrix> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getIdArticle() != null && l.getQuantite() != null && l.getQuantite() > 0
                        && l.getPrix() != null && l.getPrix().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        if (lignes.isEmpty()) {
            lignes = proformaDetailRepo.findByIdProforma(proforma.getId()).stream().map(d -> {
                Forms.LignePrix l = new Forms.LignePrix();
                l.setIdArticle(d.getIdArticle());
                l.setQuantite(d.getQuantite());
                l.setPrix(d.getPrix());
                return l;
            }).toList();
        }
        if (lignes.isEmpty()) throw new IllegalArgumentException("Le bon de commande doit contenir au moins une ligne.");
        Set<Integer> vus = new HashSet<>();
        for (Forms.LignePrix l : lignes) {
            if (!vus.add(l.getIdArticle())) throw new IllegalArgumentException("Article en double dans le bon de commande.");
        }
        BonDeCommandeStatut statut = bcStatutRepo.findByVal("en_attente")
                .orElseThrow(() -> new IllegalStateException("Statut BC 'en_attente' introuvable."));
        BonDeCommande bc = new BonDeCommande();
        bc.setIdDemandeAchat(da.getId());
        bc.setIdFournisseur(idFournisseur);
        bc.setIdProforma(proforma.getId());
        bc.setIdStatut(statut.getId());
        bc.setDate(form.getDate() != null ? form.getDate() : LocalDate.now());
        bcRepo.save(bc);
        for (Forms.LignePrix l : lignes) {
            BonDeCommandeDetail d = new BonDeCommandeDetail();
            d.setIdBC(bc.getId());
            d.setIdArticle(l.getIdArticle());
            d.setQuantite(l.getQuantite());
            d.setPrix(l.getPrix());
            bcDetailRepo.save(d);
        }
        BigDecimal totalBc = lignes.stream()
                .map(l -> l.getPrix().multiply(BigDecimal.valueOf(l.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String ref = "BC-" + String.format("%06d", bc.getId());
        auditService.log(user, "CREATION_BC", "BonDeCommande", bc.getId(), ref,
                "Création du bon de commande " + ref, null, "en_attente",
                "Fournisseur " + lookup.nomFournisseur(idFournisseur) + " ; DA-" + String.format("%06d", da.getId())
                        + " ; total " + totalBc.stripTrailingZeros().toPlainString() + " Ar");
        notificationService.notifierRoles(java.util.List.of("magasinier"), "BC_CREE",
                "Bon de commande " + ref + " à réceptionner",
                "Fournisseur " + lookup.nomFournisseur(idFournisseur) + " ; total "
                        + totalBc.stripTrailingZeros().toPlainString() + " Ar.",
                "/bc/" + bc.getId(), ref);
        notificationService.notifierEmploye(da.getIdEmploye(), "COMMANDE_PASSEE",
                "Bon de commande " + ref + " créé",
                "Votre demande DA-" + String.format("%06d", da.getId()) + " a été commandée chez "
                        + lookup.nomFournisseur(idFournisseur) + ".",
                "/da/" + da.getId(), ref);
        return bc.getId();
    }

    public Page<BonDeCommande> rechercher(String q, Integer statutId, Integer fournisseurId, int page, int size) {
        List<BonDeCommande> all = new ArrayList<>(bcRepo.findAll());
        all.sort(Comparator.comparing(BonDeCommande::getId).reversed());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<BonDeCommande> filtered = all.stream().filter(b -> {
            if (statutId != null && !Objects.equals(b.getIdStatut(), statutId)) return false;
            if (fournisseurId != null && !Objects.equals(b.getIdFournisseur(), fournisseurId)) return false;
            if (!query.isEmpty()) {
                String hay = ("bc-" + String.format("%06d", b.getId()) + " da-" + String.format("%06d", b.getIdDemandeAchat())
                        + " " + lookup.nomFournisseur(b.getIdFournisseur()) + " " + lookup.valBcStatut(b.getIdStatut())).toLowerCase();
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
