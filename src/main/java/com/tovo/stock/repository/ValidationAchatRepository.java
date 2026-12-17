package com.tovo.stock.repository;

import com.tovo.stock.entity.ValidationAchat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ValidationAchatRepository extends JpaRepository<ValidationAchat, Integer> {
    List<ValidationAchat> findByIdDemandeAchatOrderByDateDescIdDesc(Integer idDemandeAchat);
}
