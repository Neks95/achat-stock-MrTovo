package com.tovo.stock.service;

import com.tovo.stock.entity.MvtStock;
import com.tovo.stock.entity.Stock;
import com.tovo.stock.entity.TypeMvt;
import com.tovo.stock.entity.TypeStock;
import com.tovo.stock.repository.ArticleRepository;
import com.tovo.stock.repository.MvtStockRepository;
import com.tovo.stock.repository.StockRepository;
import com.tovo.stock.repository.TypeMvtRepository;
import com.tovo.stock.repository.TypeStockRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Gestion des mouvements de stock : toute variation de stock passe par mouvementStock().
 */
@Service
public class StockService {

    private final StockRepository stockRepo;
    private final MvtStockRepository mvtRepo;
    private final TypeStockRepository typeStockRepo;
    private final TypeMvtRepository typeMvtRepo;
    private final ArticleRepository articleRepo;
    private final EntityManager entityManager;
    private final LookupService lookup;

    public StockService(StockRepository stockRepo, MvtStockRepository mvtRepo,
                        TypeStockRepository typeStockRepo, TypeMvtRepository typeMvtRepo,
                        ArticleRepository articleRepo, EntityManager entityManager, LookupService lookup) {
        this.stockRepo = stockRepo;
        this.mvtRepo = mvtRepo;
        this.typeStockRepo = typeStockRepo;
        this.typeMvtRepo = typeMvtRepo;
        this.articleRepo = articleRepo;
        this.entityManager = entityManager;
        this.lookup = lookup;
    }

    public Stock getStock(Integer idArticle, Integer idTypeStock) {
        return stockRepo.findByIdArticleAndIdTypeStock(idArticle, idTypeStock).orElse(null);
    }

    public int stockDisponible(Integer idArticle) {
        TypeStock dispo = typeStockRepo.findByVal("disponible")
                .orElseThrow(() -> new IllegalStateException("Type de stock 'disponible' introuvable"));
        return stockRepo.findByIdArticleAndIdTypeStock(idArticle, dispo.getId())
                .map(Stock::getNbre).orElse(0);
    }

    /**
     * Recherche dans l'état du stock (article, description, type de stock, quantité).
     */
    public List<Stock> rechercherStocks(String q, Integer typeStockId) {
        String query = q == null ? "" : q.trim().toLowerCase();
        List<Stock> res = new ArrayList<>();
        for (Stock s : stockRepo.findAll()) {
            if (typeStockId != null && !typeStockId.equals(s.getIdTypeStock())) continue;
            if (!query.isEmpty()) {
                String articleNom = lookup.nomArticle(s.getIdArticle());
                String articleDesc = articleRepo.findById(s.getIdArticle()).map(a -> String.valueOf(a.getDesce())).orElse("");
                String typeLabel = lookup.valTypeStock(s.getIdTypeStock());
                String hay = (articleNom + " " + articleDesc + " " + typeLabel + " " + s.getNbre()).toLowerCase();
                if (!hay.contains(query)) continue;
            }
            res.add(s);
        }
        res.sort(Comparator.comparing(Stock::getIdArticle).thenComparing(Stock::getIdTypeStock));
        return res;
    }

    /**
     * Recherche dans le journal des mouvements (article, motif, type, type de stock, période).
     */
    public List<MvtStock> rechercherMouvements(String q, Integer typeStockId, Integer typeMvtId,
                                               LocalDate dateDebut, LocalDate dateFin) {
        String query = q == null ? "" : q.trim().toLowerCase();
        List<MvtStock> res = new ArrayList<>();
        for (MvtStock m : mvtRepo.findAllByOrderByDateDescIdDesc()) {
            if (typeStockId != null && !typeStockId.equals(m.getIdTypeStock())) continue;
            if (typeMvtId != null && !typeMvtId.equals(m.getIdTypeMvt())) continue;
            if (dateDebut != null && m.getDate() != null && m.getDate().toLocalDate().isBefore(dateDebut)) continue;
            if (dateFin != null && m.getDate() != null && m.getDate().toLocalDate().isAfter(dateFin)) continue;
            if (!query.isEmpty()) {
                String hay = (lookup.nomArticle(m.getIdArticle()) + " " + lookup.valTypeStock(m.getIdTypeStock())
                        + " " + lookup.valTypeMvt(m.getIdTypeMvt()) + " " + String.valueOf(m.getMotif()) + " "
                        + lookup.formatDateTime(m.getDate()) + " " + lookup.formatDate(m.getDate() == null ? null : m.getDate().toLocalDate())
                        + " " + m.getNbre()).toLowerCase();
                if (!hay.contains(query)) continue;
            }
            res.add(m);
        }
        return res;
    }

    /**
     * Insère un mouvement (entrée ou sortie) et met à jour le stock correspondant.
     * Refuse toute sortie qui rendrait le stock négatif.
     */
    @Transactional
    public MvtStock mouvementStock(Integer idArticle, Integer idTypeStock, String typeMvtVal,
                                   int nbre, String motif, LocalDateTime date) {
        if (nbre <= 0) throw new IllegalArgumentException("La quantité du mouvement doit être strictement positive.");
        TypeMvt typeMvt = typeMvtRepo.findByVal(typeMvtVal)
                .orElseThrow(() -> new IllegalArgumentException("Type de mouvement inconnu : " + typeMvtVal));
        if (!articleRepo.existsById(idArticle)) {
            throw new IllegalArgumentException("Article introuvable (id=" + idArticle + ").");
        }
        if (!typeStockRepo.existsById(idTypeStock)) {
            throw new IllegalArgumentException("Type de stock introuvable (id=" + idTypeStock + ").");
        }
        Stock stock = stockRepo.findByIdArticleAndIdTypeStock(idArticle, idTypeStock)
                .orElseGet(() -> {
                    Stock s = new Stock();
                    s.setIdArticle(idArticle);
                    s.setIdTypeStock(idTypeStock);
                    s.setNbre(0);
                    return s;
                });
        if ("sortie".equals(typeMvtVal)) {
            if (stock.getNbre() < nbre) {
                throw new IllegalArgumentException("Stock insuffisant pour l'article #" + idArticle
                        + " (disponible : " + stock.getNbre() + ", demandé : " + nbre + ").");
            }
            stock.setNbre(stock.getNbre() - nbre);
        } else {
            stock.setNbre(stock.getNbre() + nbre);
        }
        stockRepo.save(stock);

        MvtStock mvt = new MvtStock();
        mvt.setIdTypeMvt(typeMvt.getId());
        mvt.setIdArticle(idArticle);
        mvt.setIdTypeStock(idTypeStock);
        mvt.setDate(date != null ? date : LocalDateTime.now());
        mvt.setNbre(nbre);
        mvt.setMotif(motif);
        return mvtRepo.save(mvt);
    }
}
