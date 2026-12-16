package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeReception;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeReceptionRepository extends JpaRepository<BonDeReception, Integer> {
    java.util.List<BonDeReception> findByIdBCOrderByDateDescIdDesc(Integer idBC);
    java.util.List<BonDeReception> findByIdBLOrderByDateDescIdDesc(Integer idBL);
}
