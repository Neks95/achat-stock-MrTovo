package com.tovo.stock.repository;

import com.tovo.stock.entity.Fournisseur;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FournisseurRepository extends JpaRepository<Fournisseur, Integer> {
    java.util.List<Fournisseur> findAllByOrderByNomAsc();
}
