package com.tovo.stock.repository;

import com.tovo.stock.entity.BudgetDepartement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetDepartementRepository extends JpaRepository<BudgetDepartement, Integer> {
    List<BudgetDepartement> findByAnneeOrderByIdDepartementAsc(Integer annee);
    Optional<BudgetDepartement> findByIdDepartementAndAnnee(Integer idDepartement, Integer annee);
}
