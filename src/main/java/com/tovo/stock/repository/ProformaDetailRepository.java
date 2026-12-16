package com.tovo.stock.repository;

import com.tovo.stock.entity.ProformaDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProformaDetailRepository extends JpaRepository<ProformaDetail, Integer> {
    java.util.List<ProformaDetail> findByIdProforma(Integer idProforma);
    java.util.Optional<ProformaDetail> findByIdProformaAndIdArticle(Integer idProforma, Integer idArticle);
}
