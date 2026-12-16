package com.tovo.stock.repository;

import com.tovo.stock.entity.SeuilApprobation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeuilApprobationRepository extends JpaRepository<SeuilApprobation, Integer> {
    java.util.List<SeuilApprobation> findByActifTrueOrderByNiveauAsc();
}
