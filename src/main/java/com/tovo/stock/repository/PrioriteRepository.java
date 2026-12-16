package com.tovo.stock.repository;

import com.tovo.stock.entity.Priorite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrioriteRepository extends JpaRepository<Priorite, Integer> {
    java.util.Optional<Priorite> findByIdDemandeAchat(Integer idDemandeAchat);
}
