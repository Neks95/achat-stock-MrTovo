package com.tovo.stock.service;

import com.tovo.stock.entity.AuditLog;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Journal d'audit / historique global : trace qui a fait quoi, quand, et l'état avant/après.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditRepo;
    private final LookupService lookup;

    public AuditService(AuditLogRepository auditRepo, LookupService lookup) {
        this.auditRepo = auditRepo;
        this.lookup = lookup;
    }

    public boolean peutConsulter(String roleVal) {
        return roleVal != null && List.of("direction", "chef_departement", "achat", "finance").contains(roleVal);
    }

    @Transactional
    public AuditLog log(Utilisateur user, String action, String entite, Integer idEntite, String reference,
                        String libelle, String etatAvant, String etatApres, String details) {
        AuditLog a = new AuditLog();
        a.setDateAction(LocalDateTime.now());
        if (user != null) {
            a.setIdUtilisateur(user.getId());
            a.setIdEmploye(user.getIdEmployee());
            a.setRoleVal(lookup.roleVal(user.getIdRole()));
        }
        a.setAction(action);
        a.setEntite(entite);
        a.setIdEntite(idEntite);
        a.setReference(reference);
        a.setLibelle(libelle);
        a.setEtatAvant(tronquer(etatAvant, 120));
        a.setEtatApres(tronquer(etatApres, 120));
        a.setDetails(tronquer(details, 1000));
        return auditRepo.save(a);
    }

    public void logConnexionEchec(String email) {
        AuditLog a = new AuditLog();
        a.setDateAction(LocalDateTime.now());
        a.setAction("CONNEXION_ECHEC");
        a.setEntite("Utilisateur");
        a.setReference(email);
        a.setLibelle("Échec de connexion pour « " + email + " »");
        a.setDetails("Email ou mot de passe incorrect");
        auditRepo.save(a);
    }

    private String tronquer(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    public List<String> actionsDistinctes() {
        return auditRepo.findAll().stream().map(AuditLog::getAction).filter(Objects::nonNull)
                .distinct().sorted().toList();
    }

    public List<String> entitesDistinctes() {
        return auditRepo.findAll().stream().map(AuditLog::getEntite).filter(Objects::nonNull)
                .distinct().sorted().toList();
    }

    public Page<AuditLog> rechercher(String q, String action, String entite, Integer idUtilisateur,
                                     LocalDate dateDebut, LocalDate dateFin, int page, int size) {
        List<AuditLog> all = new ArrayList<>(auditRepo.findAllByOrderByDateActionDescIdDesc());
        String query = q == null ? "" : q.trim().toLowerCase();
        List<AuditLog> filtered = all.stream().filter(a -> {
            if (action != null && !action.isBlank() && !action.equals(a.getAction())) return false;
            if (entite != null && !entite.isBlank() && !entite.equals(a.getEntite())) return false;
            if (idUtilisateur != null && !Objects.equals(a.getIdUtilisateur(), idUtilisateur)) return false;
            if (dateDebut != null && a.getDateAction() != null && a.getDateAction().toLocalDate().isBefore(dateDebut)) return false;
            if (dateFin != null && a.getDateAction() != null && a.getDateAction().toLocalDate().isAfter(dateFin)) return false;
            if (!query.isEmpty()) {
                String hay = (String.valueOf(a.getReference()) + " " + String.valueOf(a.getLibelle()) + " "
                        + String.valueOf(a.getDetails()) + " " + String.valueOf(a.getAction()) + " "
                        + String.valueOf(a.getEntite()) + " " + String.valueOf(a.getRoleVal()) + " "
                        + String.valueOf(a.getEtatAvant()) + " " + String.valueOf(a.getEtatApres()) + " "
                        + (a.getIdEmploye() == null ? "" : lookup.nomEmploye(a.getIdEmploye())) + " "
                        + (a.getIdUtilisateur() == null ? "" : lookup.emailUtilisateur(a.getIdUtilisateur())))
                        .toLowerCase();
                if (!hay.contains(query)) return false;
            }
            return true;
        }).sorted(Comparator.comparing(AuditLog::getDateAction, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AuditLog::getId, Comparator.reverseOrder()))
                .toList();
        int safeSize = size <= 0 ? 15 : size;
        int total = filtered.size();
        int from = Math.min(Math.max(page, 0) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return new PageImpl<>(filtered.subList(from, to), PageRequest.of(Math.max(page, 0), safeSize), total);
    }
}
