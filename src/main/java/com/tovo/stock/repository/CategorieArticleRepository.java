package com.tovo.stock.repository;

import com.tovo.stock.entity.CategorieArticle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategorieArticleRepository extends JpaRepository<CategorieArticle, Integer> {
    List<CategorieArticle> findAllByOrderByLibelleAsc();
    Optional<CategorieArticle> findByCode(String code);
}
