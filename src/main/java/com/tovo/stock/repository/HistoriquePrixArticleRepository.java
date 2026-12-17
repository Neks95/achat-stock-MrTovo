package com.tovo.stock.repository;

import com.tovo.stock.entity.HistoriquePrixArticle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistoriquePrixArticleRepository extends JpaRepository<HistoriquePrixArticle, Integer> {
    List<HistoriquePrixArticle> findByIdArticleOrderByDatePrixDescIdDesc(Integer idArticle);
}
