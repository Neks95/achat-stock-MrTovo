package com.tovo.stock.service;

import com.tovo.stock.entity.ApprovalStep;
import com.tovo.stock.entity.DemandeAchat;
import com.tovo.stock.entity.Parametre;
import com.tovo.stock.entity.SeuilApprobation;
import com.tovo.stock.repository.ApprovalStepRepository;
import com.tovo.stock.repository.DemandeAchatRepository;
import com.tovo.stock.repository.ParametreRepository;
import com.tovo.stock.repository.SeuilApprobationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Workflow d'approbation configurable par seuils (N1 <= 1M, N2 <= 5M, N3 au-delà par défaut).
 * Les seuils et le caractère cumulatif sont lus en base (tables seuilApprobation et parametre).
 * Règle de contrôle : le créateur de la DA ne peut jamais être l'approbateur.
 */
@Service
public class ApprobationService {

    private final SeuilApprobationRepository seuilRepo;
    private final ApprovalStepRepository stepRepo;
    private final ParametreRepository paramRepo;
    private final DemandeAchatRepository daRepo;

    public ApprobationService(SeuilApprobationRepository seuilRepo, ApprovalStepRepository stepRepo,
                              ParametreRepository paramRepo, DemandeAchatRepository daRepo) {
        this.seuilRepo = seuilRepo;
        this.stepRepo = stepRepo;
        this.paramRepo = paramRepo;
        this.daRepo = daRepo;
    }

    public boolean validationCumulative() {
        return paramRepo.findById("approbation_cumulative")
                .map(p -> "true".equalsIgnoreCase(p.getValeur().trim())).orElse(true);
    }

    public boolean toleranceActive(String cle, BigDecimal defaut) {
        return true;
    }

    public BigDecimal getTolerance(String cle, BigDecimal defaut) {
        return paramRepo.findById(cle)
                .map(p -> {
                    try { return new BigDecimal(p.getValeur().trim()); }
                    catch (Exception e) { return defaut; }
                }).orElse(defaut);
    }

    /**
     * Retourne les niveaux à valider pour un montant donné.
     * Ex : 3 200 000 Ar -> N1 (1M) puis N2 (5M), si cumulatif ; sinon seulement N2.
     */
    public List<SeuilApprobation> niveauxRequis(BigDecimal montant) {
        List<SeuilApprobation> seuils = seuilRepo.findByActifTrueOrderByNiveauAsc();
        if (seuils.isEmpty()) throw new IllegalStateException("Aucun seuil d'approbation actif configuré.");
        BigDecimal m = montant == null ? BigDecimal.ZERO : montant;
        SeuilApprobation finalLevel = null;
        for (SeuilApprobation s : seuils) {
            if (s.getMontantMax() == null || m.compareTo(s.getMontantMax()) <= 0) {
                finalLevel = s;
                break;
            }
        }
        if (finalLevel == null) finalLevel = seuils.get(seuils.size() - 1);
        List<SeuilApprobation> res = new ArrayList<>();
        if (validationCumulative()) {
            for (SeuilApprobation s : seuils) {
                if (s.getNiveau() <= finalLevel.getNiveau()) res.add(s);
            }
        } else {
            res.add(finalLevel);
        }
        return res;
    }

    public List<ApprovalStep> steps(Integer idDemandeAchat) {
        return stepRepo.findByIdDemandeAchatOrderByNiveauAscIdAsc(idDemandeAchat);
    }

    private void checkNonCreateur(DemandeAchat da, Integer approbateurId) {
        if (approbateurId == null) throw new IllegalArgumentException("Approbateur non identifié.");
        if (approbateurId.equals(da.getIdEmploye())) {
            throw new IllegalArgumentException("Le créateur de la demande ne peut pas être l'approbateur (contrôle serveur).");
        }
    }

    private ApprovalStep saveStep(DemandeAchat da, int niveau, Integer approbateurId, String decision, String motif) {
        ApprovalStep existing = stepRepo.findByIdDemandeAchatOrderByNiveauAscIdAsc(da.getId()).stream()
                .filter(s -> s.getNiveau() == niveau).findFirst().orElse(null);
        if (existing != null) {
            if ("rejete".equals(existing.getDecision())) {
                throw new IllegalStateException("Ce niveau d'approbation a déjà été rejeté.");
            }
            throw new IllegalStateException("Le niveau N" + niveau + " a déjà été validé.");
        }
        ApprovalStep s = new ApprovalStep();
        s.setIdDemandeAchat(da.getId());
        s.setNiveau(niveau);
        s.setIdApprobateur(approbateurId);
        s.setDecision(decision);
        s.setDateDecision(LocalDateTime.now());
        s.setMotif(motif);
        return stepRepo.save(s);
    }

    /**
     * Validation hiérarchique (chef de département) : valide tous les niveaux requis sauf le dernier
     * (le dernier niveau étant l'approbation finale de la Direction Générale), ou enregistre le rejet.
     */
    @Transactional
    public void validerHierarchie(DemandeAchat da, Integer approbateurId, boolean validee, String motif) {
        checkNonCreateur(da, approbateurId);
        List<SeuilApprobation> requis = niveauxRequis(da.getMontant());
        if (!validee) {
            int niveau = requis.get(0).getNiveau();
            saveStep(da, niveau, approbateurId, "rejete", motif);
            return;
        }
        for (int i = 0; i < requis.size() - 1; i++) {
            SeuilApprobation s = requis.get(i);
            boolean deja = stepRepo.findByIdDemandeAchatOrderByNiveauAscIdAsc(da.getId()).stream()
                    .anyMatch(x -> x.getNiveau() == s.getNiveau());
            if (!deja) {
                saveStep(da, s.getNiveau(), approbateurId, "approuve", motif);
            }
        }
    }

    /**
     * Approbation finale par la Direction Générale : enregistre le dernier niveau requis.
     */
    @Transactional
    public void approuverDirection(DemandeAchat da, Integer approbateurId, boolean approuvee, String motif) {
        checkNonCreateur(da, approbateurId);
        if (!approuvee && (motif == null || motif.isBlank())) {
            throw new IllegalArgumentException("Le motif de rejet est obligatoire.");
        }
        List<SeuilApprobation> requis = niveauxRequis(da.getMontant());
        List<ApprovalStep> existants = stepRepo.findByIdDemandeAchatOrderByNiveauAscIdAsc(da.getId());
        for (ApprovalStep s : existants) {
            if ("rejete".equals(s.getDecision())) throw new IllegalStateException("Un niveau a déjà rejeté cette demande.");
        }
        for (int i = 0; i < requis.size() - 1; i++) {
            int niveau = requis.get(i).getNiveau();
            boolean ok = existants.stream().anyMatch(s -> s.getNiveau() == niveau && "approuve".equals(s.getDecision()));
            if (!ok) {
                throw new IllegalStateException("Le niveau N" + niveau + " doit d'abord être validé par la hiérarchie.");
            }
        }
        SeuilApprobation dernier = requis.get(requis.size() - 1);
        saveStep(da, dernier.getNiveau(), approbateurId, approuvee ? "approuve" : "rejete", motif);
    }

    public String prochainNiveauLibelle(DemandeAchat da) {
        List<SeuilApprobation> requis = niveauxRequis(da.getMontant());
        List<ApprovalStep> existants = stepRepo.findByIdDemandeAchatOrderByNiveauAscIdAsc(da.getId());
        for (SeuilApprobation s : requis) {
            boolean ok = existants.stream().anyMatch(x -> x.getNiveau() == s.getNiveau() && "approuve".equals(x.getDecision()));
            if (!ok) return "N" + s.getNiveau() + " (" + s.getLibelle() + ")";
        }
        return "Terminé";
    }
}
