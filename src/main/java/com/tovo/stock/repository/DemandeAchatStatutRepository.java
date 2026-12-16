package com.tovo.stock.repository;

import com.tovo.stock.entity.DemandeAchatStatut;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemandeAchatStatutRepository extends JpaRepository<DemandeAchatStatut, Integer> {
    java.util.Optional<DemandeAchatStatut> findByVal(String val);
}
