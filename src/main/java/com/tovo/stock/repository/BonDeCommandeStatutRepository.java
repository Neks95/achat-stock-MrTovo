package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeCommandeStatut;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeCommandeStatutRepository extends JpaRepository<BonDeCommandeStatut, Integer> {
    java.util.Optional<BonDeCommandeStatut> findByVal(String val);
}
