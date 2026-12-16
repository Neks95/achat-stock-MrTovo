package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeLivraison;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeLivraisonRepository extends JpaRepository<BonDeLivraison, Integer> {
    java.util.List<BonDeLivraison> findByIdBCOrderByDateDescIdDesc(Integer idBC);
}
