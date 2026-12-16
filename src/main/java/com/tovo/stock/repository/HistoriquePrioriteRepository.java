package com.tovo.stock.repository;

import com.tovo.stock.entity.HistoriquePriorite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriquePrioriteRepository extends JpaRepository<HistoriquePriorite, Integer> {
    java.util.List<HistoriquePriorite> findByIdDemandeOrderByDateDescIdDesc(Integer idDemande);
    java.util.List<HistoriquePriorite> findAllByOrderByDateDescIdDesc();
}
