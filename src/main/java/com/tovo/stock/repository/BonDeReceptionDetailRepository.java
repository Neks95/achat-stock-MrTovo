package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeReceptionDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeReceptionDetailRepository extends JpaRepository<BonDeReceptionDetail, Integer> {
    java.util.List<BonDeReceptionDetail> findByIdBR(Integer idBR);
    java.util.Optional<BonDeReceptionDetail> findByIdBRAndIdArticle(Integer idBR, Integer idArticle);
}
