package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.OffreScore;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ProformaService {

    private final ProformaRepository proformaRepo;
    private final ProformaDetailRepository proformaDetailRepo;
    private final ProformaStatutRepository proformaStatutRepo;
    private final FournisseurRepository fournisseurRepo;
    private final DemandeAchatRepository daRepo;
    private final DemandeAchatDetailRepository daDetailRepo;
    private final PrioriteRepository prioriteRepo;
    private final HistoriqueStatutDaRepository histStatutRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final LookupService lookup;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public ProformaService(ProformaRepository proformaRepo, ProformaDetailRepository proformaDetailRepo,
                           ProformaStatutRepository proformaStatutRepo, FournisseurRepository fournisseurRepo,
                           DemandeAchatRepository daRepo, DemandeAchatDetailRepository daDetailRepo,
                           PrioriteRepository prioriteRepo, HistoriqueStatutDaRepository histStatutRepo,
                           DemandeAchatStatutRepository daStatutRepo, LookupService lookup,
                           AuditService auditService, NotificationService notificationService) {
        this.proformaRepo = proformaRepo;
        this.proformaDetailRepo = proformaDetailRepo;
        this.proformaStatutRepo = proformaStatutRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.daRepo = daRepo;
        this.daDetailRepo = daDetailRepo;
        this.prioriteRepo = prioriteRepo;
        this.histStatutRepo = histStatutRepo;
        this.daStatutRepo = daStatutRepo;
        this.lookup = lookup;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public Proforma get(Integer id) {
        return proformaRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Proforma introuvable."));
    }

    public List<ProformaDetail> details(Integer idProforma) {
        return proformaDetailRepo.findByIdProforma(idProforma);
    }

    public List<Proforma> parDemande(Integer idDa) {
        return proformaRepo.findByIdDemandeAchatOrderByIdAsc(idDa);
    }

    public Optional<Proforma> getProformaChoisi(Integer idDa) {
        return parDemande(idDa).stream().filter(p -> "choisi".equals(lookup.valProformaStatut(p.getIdStatut()))).findFirst();
    }

    public BigDecimal total(Proforma p) {
        return proformaDetailRepo.findByIdProforma(p.getId()).stream()
                .map(d -> d.getPrix().multiply(BigDecimal.valueOf(d.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String statutVal(Integer idProforma) {
        return lookup.valProformaStatut(get(idProforma).getIdStatut());
    }

    public String statutDa(Integer idDa) {
        return histStatutRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> lookup.valDaStatut(h.getIdStatut())).orElse("");
    }

    @Transactional
    public Integer createProforma(Forms.ProformaForm form, Utilisateur user) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat peut saisir des proformas.");
        }
        if (form.getIdDemandeAchat() == null) throw new IllegalArgumentException("Demande d'achat manquante.");
        DemandeAchat da = daRepo.findById(form.getIdDemandeAchat())
                .orElseThrow(() -> new IllegalArgumentException("Demande d'achat introuvable."));
        if (!"validee".equals(statutDa(da.getId()))) {
            throw new IllegalStateException("Les proformas ne peuvent être saisis que pour une DA validée (statut actuel : "
                    + statutDa(da.getId()) + ").");
        }
        if (form.getIdFournisseur() == null || !fournisseurRepo.existsById(form.getIdFournisseur())) {
            throw new IllegalArgumentException("Fournisseur obligatoire.");
        }
        if (form.getDelaiLivraison() == null || form.getDelaiLivraison() <= 0
                || form.getDelaiPaiement() == null || form.getDelaiPaiement() <= 0) {
            throw new IllegalArgumentException("Les délais de livraison et de paiement doivent être strictement positifs.");
        }
        Map<Integer, Integer> reliquats = new LinkedHashMap<>();
        for (DemandeAchatDetail d : daDetailRepo.findByIdDemandeAchat(da.getId())) {
            int r = d.getQuantite() - d.getQuantiteLivree();
            if (r > 0) reliquats.put(d.getIdArticle(), r);
        }
        if (reliquats.isEmpty()) throw new IllegalStateException("Cette DA n'a aucun reliquat à consulter.");

        List<Forms.LigneProforma> lignes = form.getLignes() == null ? List.of() : form.getLignes().stream()
                .filter(l -> l != null && l.getIdArticle() != null)
                .toList();
        if (lignes.isEmpty()) throw new IllegalArgumentException("La proforma doit contenir au moins une ligne.");
        Set<Integer> vus = new HashSet<>();
        for (Forms.LigneProforma l : lignes) {
            if (!vus.add(l.getIdArticle())) throw new IllegalArgumentException("Article en double dans la proforma.");
            if (!reliquats.containsKey(l.getIdArticle())) {
                throw new IllegalArgumentException("L'article #" + l.getIdArticle() + " ne fait pas partie du reliquat de la DA.");
            }
            if (l.getQuantite() == null || l.getQuantite() <= 0 || !l.getQuantite().equals(reliquats.get(l.getIdArticle()))) {
                throw new IllegalArgumentException("La quantité de l'article « " + lookup.nomArticle(l.getIdArticle())
                        + " » doit correspondre au reliquat (" + reliquats.get(l.getIdArticle()) + ").");
            }
            if (l.getPrix() == null || l.getPrix().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Le prix unitaire doit être strictement positif pour « "
                        + lookup.nomArticle(l.getIdArticle()) + " ».");
            }
        }
        for (Integer idArticle : reliquats.keySet()) {
            if (!vus.contains(idArticle)) {
                throw new IllegalArgumentException("Le reliquat de l'article « " + lookup.nomArticle(idArticle)
                        + " » doit être inclus dans la proforma.");
            }
        }
        ProformaStatut statutCree = proformaStatutRepo.findByVal("cree")
                .orElseThrow(() -> new IllegalStateException("Statut proforma 'cree' introuvable."));
        Proforma p = new Proforma();
        p.setIdDemandeAchat(da.getId());
        p.setIdFournisseur(form.getIdFournisseur());
        p.setIdStatut(statutCree.getId());
        p.setDelaiLivraison(form.getDelaiLivraison());
        p.setDelaiPaiement(form.getDelaiPaiement());
        proformaRepo.save(p);
        for (Forms.LigneProforma l : lignes) {
            ProformaDetail d = new ProformaDetail();
            d.setIdProforma(p.getId());
            d.setIdArticle(l.getIdArticle());
            d.setQuantite(l.getQuantite());
            d.setPrix(l.getPrix());
            proformaDetailRepo.save(d);
        }
        java.math.BigDecimal totalPf = lignes.stream()
                .map(l -> l.getPrix().multiply(BigDecimal.valueOf(l.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String ref = "PF-" + String.format("%06d", p.getId());
        auditService.log(user, "CREATION_PROFORMA", "Proforma", p.getId(), ref,
                "Création du proforma " + ref + " (" + lookup.nomFournisseur(p.getIdFournisseur()) + ")",
                null, "cree", "DA-" + String.format("%06d", da.getId()) + " ; total "
                        + totalPf.stripTrailingZeros().toPlainString() + " Ar ; délais "
                        + p.getDelaiLivraison() + " j / " + p.getDelaiPaiement() + " j");
        return p.getId();
    }

    public Page<Proforma> rechercher(String q, Integer statutId, Integer idDa, Integer idFournisseur, int page, int size) {
        List<Proforma> all = new ArrayList<>(proformaRepo.findAll());
        all.sort(Comparator.comparing(Proforma::getId).reversed());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<Proforma> filtered = all.stream().filter(p -> {
            if (statutId != null && !Objects.equals(p.getIdStatut(), statutId)) return false;
            if (idDa != null && !Objects.equals(p.getIdDemandeAchat(), idDa)) return false;
            if (idFournisseur != null && !Objects.equals(p.getIdFournisseur(), idFournisseur)) return false;
            if (!query.isEmpty()) {
                String hay = ("pf-" + p.getId() + " da-" + String.format("%06d", p.getIdDemandeAchat()) + " "
                        + lookup.nomFournisseur(p.getIdFournisseur()) + " " + lookup.valProformaStatut(p.getIdStatut())).toLowerCase();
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

    /**
     * Suggère la meilleure offre parmi les proformas d'une DA (au moins 3 proformas obligatoires).
     * score = 0,5 x (prixMin / prix) + 0,3 x (delaiMin / delaiLivraison) + 0,2 x (delaiPaiement / delaiPaiementMax)
     */
    public List<OffreScore> suggererMeilleureOffre(Integer idDa) {
        List<Proforma> proformas = parDemande(idDa);
        if (proformas.size() < 3) {
            throw new IllegalStateException("Au moins 3 proformas sont obligatoires pour suggérer une offre (actuellement : "
                    + proformas.size() + ").");
        }
        List<OffreScore> scores = new ArrayList<>();
        BigDecimal prixMin = null;
        Integer delaiMin = null;
        Integer paiementMax = null;
        for (Proforma p : proformas) {
            BigDecimal total = total(p);
            if (total.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("Le proforma PF-" + p.getId() + " a un montant nul.");
            }
            if (p.getDelaiLivraison() == null || p.getDelaiLivraison() <= 0
                    || p.getDelaiPaiement() == null || p.getDelaiPaiement() <= 0) {
                throw new IllegalStateException("Les délais du proforma PF-" + p.getId() + " doivent être strictement positifs.");
            }
            if (prixMin == null || total.compareTo(prixMin) < 0) prixMin = total;
            if (delaiMin == null || p.getDelaiLivraison() < delaiMin) delaiMin = p.getDelaiLivraison();
            if (paiementMax == null || p.getDelaiPaiement() > paiementMax) paiementMax = p.getDelaiPaiement();
            OffreScore o = new OffreScore();
            o.setProforma(p);
            o.setFournisseur(lookup.fournisseur(p.getIdFournisseur()));
            o.setTotal(total);
            o.setDelaiLivraison(p.getDelaiLivraison());
            o.setDelaiPaiement(p.getDelaiPaiement());
            scores.add(o);
        }
        Priorite priorite = prioriteRepo.findByIdDemandeAchat(idDa).orElse(null);
        for (OffreScore o : scores) {
            double s1 = 0.5 * (prixMin.doubleValue() / o.getTotal().doubleValue());
            double s2 = 0.3 * ((double) delaiMin / o.getDelaiLivraison());
            double s3 = 0.2 * ((double) o.getDelaiPaiement() / paiementMax);
            o.setScore(s1 + s2 + s3);
            List<String> alertes = new ArrayList<>();
            boolean hors = false;
            if (priorite != null) {
                if (priorite.getPrix() != null) {
                    o.setEcartPrix(o.getTotal().subtract(priorite.getPrix()));
                    if (o.getEcartPrix().compareTo(BigDecimal.ZERO) > 0) {
                        hors = true;
                        alertes.add("Prix total dépasse la priorité budget de "
                                + priorite.getPrix().stripTrailingZeros().toPlainString() + " Ar");
                    }
                }
                if (priorite.getDelaiLivraison() != null) {
                    o.setEcartLivraison(o.getDelaiLivraison() - priorite.getDelaiLivraison());
                    if (o.getEcartLivraison() > 0) {
                        hors = true;
                        alertes.add("Délai de livraison dépasse la priorité de " + priorite.getDelaiLivraison() + " jour(s)");
                    }
                }
                if (priorite.getDelaiPaiement() != null) {
                    o.setEcartPaiement(o.getDelaiPaiement() - priorite.getDelaiPaiement());
                    if (o.getEcartPaiement() < 0) {
                        hors = true;
                        alertes.add("Délai de paiement inférieur à la priorité de " + priorite.getDelaiPaiement() + " jour(s)");
                    }
                }
            }
            o.setHorsPriorite(hors);
            o.setAlertes(String.join(" ; ", alertes));
        }
        scores.sort(Comparator.comparingDouble(OffreScore::getScore).reversed());
        scores.get(0).setRecommande(true);
        return scores;
    }

    @Transactional
    public Integer sendChoice(Integer idDa, Integer idProforma, Utilisateur user, String motif) {
        String role = lookup.roleVal(user.getIdRole());
        if (!"achat".equals(role) && !"direction".equals(role)) {
            throw new IllegalStateException("Seul le service achat peut envoyer le choix de l'offre.");
        }
        if (!"validee".equals(statutDa(idDa))) {
            throw new IllegalStateException("La DA doit être au statut « validée » pour choisir une offre (statut actuel : "
                    + statutDa(idDa) + ").");
        }
        List<OffreScore> offres;
        try {
            offres = suggererMeilleureOffre(idDa);
        } catch (IllegalStateException e) {
            throw e;
        }
        Proforma selected = proformaRepo.findById(idProforma)
                .orElseThrow(() -> new IllegalArgumentException("Proforma introuvable."));
        if (!Objects.equals(selected.getIdDemandeAchat(), idDa)) {
            throw new IllegalArgumentException("Ce proforma n'appartient pas à la demande d'achat.");
        }
        OffreScore choisie = offres.stream().filter(o -> o.getProforma().getId().equals(idProforma)).findFirst()
                .orElseThrow();
        OffreScore recommandee = offres.stream().filter(OffreScore::isRecommande).findFirst().orElseThrow();
        if (!choisie.isRecommande() && (motif == null || motif.isBlank())) {
            throw new IllegalArgumentException("Un motif est obligatoire si l'offre choisie n'est pas l'offre recommandée.");
        }
        ProformaStatut choisi = proformaStatutRepo.findByVal("choisi").orElseThrow();
        ProformaStatut cree = proformaStatutRepo.findByVal("cree").orElseThrow();
        for (Proforma p : parDemande(idDa)) {
            p.setIdStatut(p.getId().equals(idProforma) ? choisi.getId() : cree.getId());
            proformaRepo.save(p);
        }
        String motifHist;
        if (choisie.isRecommande()) {
            String complement = (motif == null || motif.isBlank()) ? "" : " — " + motif.trim();
            motifHist = String.format(Locale.FRANCE, "Offre %s retenue (offre recommandée, score %.4f)%s",
                    lookup.nomFournisseur(selected.getIdFournisseur()), choisie.getScore(), complement);
        } else {
            motifHist = String.format(Locale.FRANCE,
                    "Choix hors offre recommandée (%s, score %.4f) : %s",
                    lookup.nomFournisseur(recommandee.getProforma().getIdFournisseur()),
                    recommandee.getScore(), motif.trim());
        }
        DemandeAchatStatut statutSoumise = daStatutRepo.findByVal("soumise").orElseThrow();
        HistoriqueStatutDa h = new HistoriqueStatutDa();
        h.setIdDemandeAchat(idDa);
        h.setIdStatut(statutSoumise.getId());
        h.setDate(LocalDateTime.now());
        h.setMotif(motifHist);
        histStatutRepo.save(h);
        String refPf = "PF-" + String.format("%06d", selected.getId());
        auditService.log(user, "CHOIX_PROFORMA", "Proforma", selected.getId(), refPf,
                "Choix du proforma " + refPf, "cree", "choisi", motifHist);
        String refDa = "DA-" + String.format("%06d", idDa);
        auditService.log(user, "SOUMISSION_DA", "DemandeAchat", idDa, refDa,
                "Soumission de " + refDa + " pour approbation", "validee", "soumise", motifHist);
        DemandeAchat da = daRepo.findById(idDa).orElse(null);
        boolean autoApprouvee = da != null && lookup.estUtilisateurDirection(da.getIdEmploye());
        if (autoApprouvee) {
            // Règle métier : une DA créée par la Direction Générale est auto-approuvée (approbation finale ignorée).
            DemandeAchatStatut statutApprouvee = daStatutRepo.findByVal("approuvee").orElseThrow();
            HistoriqueStatutDa ha = new HistoriqueStatutDa();
            ha.setIdDemandeAchat(idDa);
            ha.setIdStatut(statutApprouvee.getId());
            ha.setDate(LocalDateTime.now());
            ha.setMotif("Auto-approbation : DA créée par la Direction Générale");
            histStatutRepo.save(ha);
            auditService.log(user, "AUTO_APPROBATION_DA", "DemandeAchat", idDa, refDa,
                    "Auto-approbation de " + refDa + " (approbation finale)", "soumise", "approuvee",
                    "Demande créée par la Direction Générale : approbation finale automatique ; " + motifHist);
            notificationService.notifierRoles(java.util.List.of("achat"), "DA_APPROUVEE",
                    "Commande à créer pour " + refDa,
                    "La DA est approuvée automatiquement (Direction Générale) : créez le bon de commande.",
                    "/bc/form?daId=" + idDa, refDa);
            notificationService.notifierEmploye(da.getIdEmploye(), "DA_APPROUVEE",
                    "Demande " + refDa + " approuvée",
                    "Votre demande d'achat a été approuvée automatiquement (créée par la Direction Générale).",
                    "/da/" + idDa, refDa);
        } else {
            notificationService.notifierRoles(java.util.List.of("direction"), "APPROBATION_ATTENTE",
                    "Demande " + refDa + " en attente d'approbation",
                    "Offre " + lookup.nomFournisseur(selected.getIdFournisseur()) + " retenue (" + motifHist + ").",
                    "/da/" + idDa + "/approbation", refDa);
            if (da != null) {
                notificationService.notifierEmploye(da.getIdEmploye(), "DA_SOUMISE",
                        "Demande " + refDa + " soumise pour approbation",
                        "L'offre " + lookup.nomFournisseur(selected.getIdFournisseur()) + " a été retenue.",
                        "/da/" + idDa, refDa);
            }
        }
        return selected.getId();
    }
}
