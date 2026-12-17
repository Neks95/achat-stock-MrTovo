package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.Facture;
import com.tovo.stock.entity.FactureStatut;
import com.tovo.stock.entity.Paiement;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.FactureRepository;
import com.tovo.stock.repository.FactureStatutRepository;
import com.tovo.stock.repository.PaiementRepository;
import com.tovo.stock.repository.TypePaiementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class PaiementService {

    private final PaiementRepository paiementRepo;
    private final FactureRepository factureRepo;
    private final FactureStatutRepository factureStatutRepo;
    private final TypePaiementRepository typePaiementRepo;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public PaiementService(PaiementRepository paiementRepo, FactureRepository factureRepo,
                           FactureStatutRepository factureStatutRepo, TypePaiementRepository typePaiementRepo,
                           LookupService lookup, AuditService auditService, NotificationService notificationService) {
        this.paiementRepo = paiementRepo;
        this.factureRepo = factureRepo;
        this.factureStatutRepo = factureStatutRepo;
        this.typePaiementRepo = typePaiementRepo;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public Paiement get(Integer id) {
        return paiementRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Paiement introuvable."));
    }

    public List<Paiement> parFacture(Integer idFacture) {
        return paiementRepo.findByIdFactureOrderByDateAscIdAsc(idFacture);
    }

    public BigDecimal totalPaye(Integer idFacture) {
        return parFacture(idFacture).stream().map(Paiement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public Integer createPaiement(Forms.PaiementForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"finance".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service finance peut enregistrer des paiements.");
        }
        if (form.getIdFacture() == null) throw new IllegalArgumentException("Facture obligatoire.");
        Facture f = factureRepo.findById(form.getIdFacture())
                .orElseThrow(() -> new IllegalArgumentException("Facture introuvable."));
        if (!Boolean.TRUE.equals(f.getValideeFinance()) || "bloquee".equals(lookup.valFactureStatut(f.getIdStatut()))) {
            throw new IllegalStateException("Cette facture n'est pas validée par la finance : paiement impossible.");
        }
        if (form.getMontant() == null || form.getMontant().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant du paiement doit être strictement positif.");
        }
        if (form.getIdTypePaiement() == null || typePaiementRepo.findById(form.getIdTypePaiement()).isEmpty()) {
            throw new IllegalArgumentException("Type de paiement obligatoire.");
        }
        BigDecimal dejaPaye = totalPaye(f.getId());
        BigDecimal reste = f.getMontantTTC().subtract(dejaPaye);
        if (reste.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Cette facture est déjà entièrement payée.");
        }
        if (form.getMontant().compareTo(reste) > 0) {
            throw new IllegalArgumentException("Le montant (" + form.getMontant().toPlainString()
                    + " Ar) dépasse le reste à payer (" + reste.toPlainString() + " Ar).");
        }
        String etatAvant = lookup.valFactureStatut(f.getIdStatut());
        Paiement p = new Paiement();
        p.setIdFacture(f.getId());
        p.setDate(form.getDate() != null ? form.getDate() : LocalDate.now());
        p.setMontant(form.getMontant());
        p.setIdTypePaiement(form.getIdTypePaiement());
        paiementRepo.save(p);

        BigDecimal nouveauTotal = dejaPaye.add(form.getMontant());
        String nouveauStatut = nouveauTotal.compareTo(f.getMontantTTC()) == 0 ? "payee" : "partiellement_payee";
        FactureStatut st = factureStatutRepo.findByVal(nouveauStatut)
                .orElseThrow(() -> new IllegalStateException("Statut facture inconnu : " + nouveauStatut));
        f.setIdStatut(st.getId());
        factureRepo.save(f);
        String ref = "PAY-" + String.format("%06d", p.getId());
        auditService.log(user, "CREATION_PAIEMENT", "Paiement", p.getId(), ref,
                "Paiement " + ref + " de la facture " + f.getNumero(), etatAvant, nouveauStatut,
                "Montant " + form.getMontant().stripTrailingZeros().toPlainString() + " Ar ; type "
                        + lookup.valTypePaiement(form.getIdTypePaiement()) + " ; reste après paiement "
                        + f.getMontantTTC().subtract(nouveauTotal).stripTrailingZeros().toPlainString() + " Ar");
        notificationService.notifierRoles(java.util.List.of("achat"), "PAIEMENT",
                "Paiement " + ref + " enregistré",
                "Facture " + f.getNumero() + " : " + form.getMontant().stripTrailingZeros().toPlainString()
                        + " Ar payés (" + nouveauStatut + ").",
                "/facture/" + f.getId(), ref);
        return p.getId();
    }

    public Page<Paiement> rechercher(String q, Integer factureId, Integer typeId, int page, int size) {
        List<Paiement> all = new ArrayList<>(paiementRepo.findAllByOrderByDateDescIdDesc());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<Paiement> filtered = all.stream().filter(p -> {
            if (factureId != null && !Objects.equals(p.getIdFacture(), factureId)) return false;
            if (typeId != null && !Objects.equals(p.getIdTypePaiement(), typeId)) return false;
            if (!query.isEmpty()) {
                String numFacture = factureRepo.findById(p.getIdFacture()).map(Facture::getNumero).orElse("");
                String hay = ("pay-" + String.format("%06d", p.getId()) + " " + numFacture + " "
                        + lookup.valTypePaiement(p.getIdTypePaiement()) + " " + p.getDate()).toLowerCase();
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

    public List<Facture> facturesPayables() {
        return factureRepo.findAllByOrderByDateDescIdDesc().stream()
                .filter(f -> Boolean.TRUE.equals(f.getValideeFinance())
                        && !"payee".equals(lookup.valFactureStatut(f.getIdStatut()))
                        && !"bloquee".equals(lookup.valFactureStatut(f.getIdStatut())))
                .toList();
    }
}
