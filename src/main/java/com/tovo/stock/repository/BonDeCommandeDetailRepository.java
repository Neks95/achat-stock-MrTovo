package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeCommandeDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeCommandeDetailRepository extends JpaRepository<BonDeCommandeDetail, Integer> {
    java.util.List<BonDeCommandeDetail> findByIdBC(Integer idBC);
    java.util.Optional<BonDeCommandeDetail> findByIdBCAndIdArticle(Integer idBC, Integer idArticle);
}
