package com.tovo.stock.repository;

import com.tovo.stock.entity.Departement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartementRepository extends JpaRepository<Departement, Integer> {
    java.util.List<Departement> findAllByOrderByNomAsc();
}
