package com.tovo.stock.repository;

import com.tovo.stock.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaiementRepository extends JpaRepository<Paiement, Integer> {
    java.util.List<Paiement> findByIdFactureOrderByDateAscIdAsc(Integer idFacture);
    java.util.List<Paiement> findAllByOrderByDateDescIdDesc();
}
