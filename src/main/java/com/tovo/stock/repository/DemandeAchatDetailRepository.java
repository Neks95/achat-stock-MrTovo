package com.tovo.stock.repository;

import com.tovo.stock.entity.DemandeAchatDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemandeAchatDetailRepository extends JpaRepository<DemandeAchatDetail, Integer> {
    java.util.List<DemandeAchatDetail> findByIdDemandeAchat(Integer idDemandeAchat);
    void deleteByIdDemandeAchat(Integer idDemandeAchat);
}
