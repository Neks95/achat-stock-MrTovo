package com.tovo.stock.repository;

import com.tovo.stock.entity.AvoirFournisseur;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvoirFournisseurRepository extends JpaRepository<AvoirFournisseur, Integer> {
    java.util.Optional<AvoirFournisseur> findByIdBonDeRetour(Integer idBonDeRetour);
    java.util.List<AvoirFournisseur> findAllByOrderByDateDescIdDesc();
}
