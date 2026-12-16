package com.tovo.stock.repository;

import com.tovo.stock.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Integer> {
    java.util.Optional<Utilisateur> findByEmailIgnoreCase(String email);
    java.util.Optional<Utilisateur> findByIdEmployee(Integer idEmployee);
}
