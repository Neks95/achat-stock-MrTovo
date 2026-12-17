package com.tovo.stock.repository;

import com.tovo.stock.entity.ProduitCandidat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProduitCandidatRepository extends JpaRepository<ProduitCandidat, Integer> {
    Optional<ProduitCandidat> findByIdDemandeAchatDetail(Integer idDemandeAchatDetail);
    List<ProduitCandidat> findByStatutInOrderByIdDesc(List<String> statuts);
    Optional<ProduitCandidat> findByDesignationNormaliseeAndStatut(String designationNormalisee, String statut);
    List<ProduitCandidat> findByStatutOrderByIdDesc(String statut);
}
