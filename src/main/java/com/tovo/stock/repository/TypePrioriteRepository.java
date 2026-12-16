package com.tovo.stock.repository;

import com.tovo.stock.entity.TypePriorite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TypePrioriteRepository extends JpaRepository<TypePriorite, Integer> {
    java.util.Optional<TypePriorite> findByVal(String val);
}
