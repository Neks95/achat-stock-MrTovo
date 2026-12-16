package com.tovo.stock.repository;

import com.tovo.stock.entity.ReceptionStatut;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceptionStatutRepository extends JpaRepository<ReceptionStatut, Integer> {
    java.util.Optional<ReceptionStatut> findByVal(String val);
}
