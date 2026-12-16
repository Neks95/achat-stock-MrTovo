package com.tovo.stock.repository;

import com.tovo.stock.entity.HistoriqueStatutDa;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriqueStatutDaRepository extends JpaRepository<HistoriqueStatutDa, Integer> {
    java.util.List<HistoriqueStatutDa> findByIdDemandeAchatOrderByDateAscIdAsc(Integer idDemandeAchat);
    java.util.List<HistoriqueStatutDa> findByIdDemandeAchatOrderByDateDescIdDesc(Integer idDemandeAchat);
    java.util.Optional<HistoriqueStatutDa> findFirstByIdDemandeAchatOrderByDateDescIdDesc(Integer idDemandeAchat);
}
