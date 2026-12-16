package com.tovo.stock.repository;

import com.tovo.stock.entity.FactureStatut;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FactureStatutRepository extends JpaRepository<FactureStatut, Integer> {
    java.util.Optional<FactureStatut> findByVal(String val);
}
