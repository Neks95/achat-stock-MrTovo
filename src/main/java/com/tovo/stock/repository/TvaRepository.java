package com.tovo.stock.repository;

import com.tovo.stock.entity.Tva;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TvaRepository extends JpaRepository<Tva, Integer> {
    java.util.Optional<Tva> findFirstByOrderByIdAsc();
}
