package com.tovo.stock.repository;

import com.tovo.stock.entity.BonDeRetour;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonDeRetourRepository extends JpaRepository<BonDeRetour, Integer> {
    java.util.List<BonDeRetour> findByIdBRDetailOrderByDateDescIdDesc(Integer idBRDetail);
    java.util.List<BonDeRetour> findAllByOrderByDateDescIdDesc();
}
