package com.tovo.stock.repository;

import com.tovo.stock.entity.FactureDetail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FactureDetailRepository extends JpaRepository<FactureDetail, Integer> {
    java.util.List<FactureDetail> findByIdFacture(Integer idFacture);
}
