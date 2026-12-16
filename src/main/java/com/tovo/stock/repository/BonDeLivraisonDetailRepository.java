package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeLivraisonDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeLivraisonDetailRepository extends JpaRepository<BonDeLivraisonDetail, Integer> {
    java.util.List<BonDeLivraisonDetail> findByIdBL(Integer idBL);
    java.util.Optional<BonDeLivraisonDetail> findByIdBLAndIdArticle(Integer idBL, Integer idArticle);
}
