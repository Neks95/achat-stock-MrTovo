package com.tovo.stock.repository;

import com.tovo.stock.entity.ProformaStatut;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProformaStatutRepository extends JpaRepository<ProformaStatut, Integer> {
    java.util.Optional<ProformaStatut> findByVal(String val);
}
