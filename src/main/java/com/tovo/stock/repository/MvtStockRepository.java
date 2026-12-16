package com.tovo.stock.repository;

import com.tovo.stock.entity.MvtStock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MvtStockRepository extends JpaRepository<MvtStock, Integer> {
    java.util.List<MvtStock> findAllByOrderByDateDescIdDesc();
}
