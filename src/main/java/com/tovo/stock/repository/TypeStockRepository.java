package com.tovo.stock.repository;

import com.tovo.stock.entity.TypeStock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TypeStockRepository extends JpaRepository<TypeStock, Integer> {
    java.util.Optional<TypeStock> findByVal(String val);
}
