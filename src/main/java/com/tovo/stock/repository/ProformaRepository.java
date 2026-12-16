package com.tovo.stock.repository;

import com.tovo.stock.entity.Proforma;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProformaRepository extends JpaRepository<Proforma, Integer> {
    java.util.List<Proforma> findByIdDemandeAchatOrderByIdAsc(Integer idDemandeAchat);
    long countByIdDemandeAchat(Integer idDemandeAchat);
}
