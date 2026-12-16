package com.tovo.stock.repository;

import com.tovo.stock.entity.Article;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleRepository extends JpaRepository<Article, Integer> {
    java.util.List<Article> findAllByOrderByValAsc();
}
