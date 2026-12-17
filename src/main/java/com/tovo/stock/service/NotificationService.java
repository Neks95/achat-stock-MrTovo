package com.tovo.stock.service;

import com.tovo.stock.entity.Notification;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.NotificationRepository;
import com.tovo.stock.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Notifications internes aux utilisateurs (badge topbar + page /notifications).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepo;
    private final UtilisateurRepository utilisateurRepo;
    private final LookupService lookup;

    public NotificationService(NotificationRepository notificationRepo, UtilisateurRepository utilisateurRepo,
                               LookupService lookup) {
        this.notificationRepo = notificationRepo;
        this.utilisateurRepo = utilisateurRepo;
        this.lookup = lookup;
    }

    @Transactional
    public Notification creer(Integer idUtilisateur, String type, String titre, String message,
                              String lien, String reference) {
        if (idUtilisateur == null) return null;
        Notification n = new Notification();
        n.setIdUtilisateur(idUtilisateur);
        n.setType(type);
        n.setTitre(tronquer(titre, 200));
        n.setMessage(tronquer(message, 500));
        n.setLien(lien);
        n.setReference(tronquer(reference, 80));
        n.setLu(false);
        n.setDateCreation(LocalDateTime.now());
        return notificationRepo.save(n);
    }

    private String tronquer(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    public void notifierEmploye(Integer idEmployee, String type, String titre, String message,
                                String lien, String reference) {
        if (idEmployee == null) return;
        utilisateurRepo.findByIdEmployee(idEmployee)
                .ifPresent(u -> creer(u.getId(), type, titre, message, lien, reference));
    }

    public void notifierRoles(List<String> roles, String type, String titre, String message,
                              String lien, String reference) {
        if (roles == null || roles.isEmpty()) return;
        for (Utilisateur u : utilisateurRepo.findAll()) {
            if (roles.contains(lookup.roleVal(u.getIdRole()))) {
                creer(u.getId(), type, titre, message, lien, reference);
            }
        }
    }

    public void notifierDepartementParRole(Integer idDepartement, String roleVal, String type, String titre,
                                           String message, String lien, String reference) {
        if (idDepartement == null || roleVal == null) return;
        for (Utilisateur u : utilisateurRepo.findAll()) {
            if (!roleVal.equals(lookup.roleVal(u.getIdRole()))) continue;
            if (Objects.equals(lookup.departementDeEmploye(u.getIdEmployee()), idDepartement)) {
                creer(u.getId(), type, titre, message, lien, reference);
            }
        }
    }

    public List<Notification> lister(Utilisateur user) {
        if (user == null) return List.of();
        return notificationRepo.findByIdUtilisateurOrderByDateCreationDescIdDesc(user.getId());
    }

    public List<Notification> nonLues(Utilisateur user) {
        if (user == null) return List.of();
        return notificationRepo.findByIdUtilisateurAndLuFalseOrderByDateCreationDescIdDesc(user.getId());
    }

    public long compterNonLues(Utilisateur user) {
        if (user == null) return 0;
        return notificationRepo.countByIdUtilisateurAndLuFalse(user.getId());
    }

    @Transactional
    public Notification marquerLue(Integer id, Utilisateur user) {
        if (id == null || user == null) return null;
        Notification n = notificationRepo.findById(id).orElse(null);
        if (n == null || !Objects.equals(n.getIdUtilisateur(), user.getId())) return null;
        if (!Boolean.TRUE.equals(n.getLu())) {
            n.setLu(true);
            notificationRepo.save(n);
        }
        return n;
    }

    @Transactional
    public void toutMarquerLues(Utilisateur user) {
        if (user == null) return;
        for (Notification n : nonLues(user)) {
            n.setLu(true);
            notificationRepo.save(n);
        }
    }
}
