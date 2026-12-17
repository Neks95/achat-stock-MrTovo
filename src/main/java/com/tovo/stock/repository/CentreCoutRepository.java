package com.tovo.stock.repository;

import com.tovo.stock.entity.CentreCout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CentreCoutRepository extends JpaRepository<CentreCout, Integer> {
    List<CentreCout> findByActifTrueOrderByCodeAsc();
    List<CentreCout> findAllByOrderByCodeAsc();
    Optional<CentreCout> findByCode(String code);
}
