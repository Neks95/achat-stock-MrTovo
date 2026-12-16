package com.tovo.stock.repository;

import com.tovo.stock.entity.TypePaiement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TypePaiementRepository extends JpaRepository<TypePaiement, Integer> {
    java.util.Optional<TypePaiement> findByVal(String val);
}
