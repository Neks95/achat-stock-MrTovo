package com.tovo.stock.repository;

import com.tovo.stock.entity.Facture;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FactureRepository extends JpaRepository<Facture, Integer> {
    java.util.List<Facture> findByIdBROrderByIdDesc(Integer idBR);
    java.util.Optional<Facture> findByNumero(String numero);
    java.util.List<Facture> findAllByOrderByDateDescIdDesc();
    boolean existsByNumero(String numero);
}
