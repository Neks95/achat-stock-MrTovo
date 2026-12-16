package com.tovo.stock.repository;

import com.tovo.stock.entity.Poste;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PosteRepository extends JpaRepository<Poste, Integer> {
    java.util.List<Poste> findByIdServiceOrderByNomAsc(Integer idService);
}
