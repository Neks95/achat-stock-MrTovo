package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeCommande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BonDeCommandeRepository extends JpaRepository<BonDeCommande, Integer> {
    List<BonDeCommande> findByIdDemandeAchatOrderByIdDesc(Integer idDemandeAchat);
    Optional<BonDeCommande> findByIdProforma(Integer idProforma);
}
