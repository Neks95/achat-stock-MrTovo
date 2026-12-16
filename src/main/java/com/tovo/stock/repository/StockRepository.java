package com.tovo.stock.repository;

import com.tovo.stock.entity.Stock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockRepository extends JpaRepository<Stock, Integer> {
    java.util.Optional<Stock> findByIdArticleAndIdTypeStock(Integer idArticle, Integer idTypeStock);
    java.util.List<Stock> findByIdArticle(Integer idArticle);
}
