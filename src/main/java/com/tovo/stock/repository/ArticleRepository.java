package com.tovo.stock.repository;

import com.tovo.stock.entity.Article;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleRepository extends JpaRepository<Article, Integer> {
    java.util.List<Article> findAllByOrderByValAsc();
    java.util.Optional<Article> findByDesignationNormalisee(String designationNormalisee);
    java.util.List<Article> findByActifTrueOrderByValAsc();
    java.util.List<Article> findByIdCategorieOrderByValAsc(Integer idCategorie);
    long countByIdCategorieAndPrixReferenceIsNotNullAndActifTrue(Integer idCategorie);
}
