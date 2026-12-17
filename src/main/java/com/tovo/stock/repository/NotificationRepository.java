package com.tovo.stock.repository;

import com.tovo.stock.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {
    List<Notification> findByIdUtilisateurOrderByDateCreationDescIdDesc(Integer idUtilisateur);
    List<Notification> findByIdUtilisateurAndLuFalseOrderByDateCreationDescIdDesc(Integer idUtilisateur);
    long countByIdUtilisateurAndLuFalse(Integer idUtilisateur);
}
