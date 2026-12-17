package com.tovo.stock.service;

import com.tovo.stock.dto.PrixSuggestion;
import com.tovo.stock.entity.Article;
import com.tovo.stock.entity.CategorieArticle;
import com.tovo.stock.entity.HistoriquePrixArticle;
import com.tovo.stock.repository.ArticleRepository;
import com.tovo.stock.repository.CategorieArticleRepository;
import com.tovo.stock.repository.HistoriquePrixArticleRepository;
import com.tovo.stock.repository.ParametreRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Moteur de proposition de prix pour les demandes d'achat.
 * Ordre de priorité : prix catalogue → dernier prix connu → moyenne catégorie → à valider.
 */
@Service
public class PrixEstimationService {

    private final ArticleRepository articleRepo;
    private final CategorieArticleRepository categorieRepo;
    private final HistoriquePrixArticleRepository histPrixRepo;
    private final ParametreRepository paramRepo;

    public PrixEstimationService(ArticleRepository articleRepo, CategorieArticleRepository categorieRepo,
                                 HistoriquePrixArticleRepository histPrixRepo, ParametreRepository paramRepo) {
        this.articleRepo = articleRepo;
        this.categorieRepo = categorieRepo;
        this.histPrixRepo = histPrixRepo;
        this.paramRepo = paramRepo;
    }

    public static String normaliser(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        n = n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        return n.replaceAll("\\s+", " ");
    }

    public boolean estimationActive() {
        return paramRepo.findById("estimation_prix_active")
                .map(p -> "true".equalsIgnoreCase(p.getValeur().trim())).orElse(true);
    }

    public int seuilMoyenne() {
        return paramRepo.findById("seuil_moyenne_categorie").map(p -> {
            try { return Math.max(1, Integer.parseInt(p.getValeur().trim())); }
            catch (Exception e) { return 3; }
        }).orElse(3);
    }

    public BigDecimal moyenneCategorie(Integer idCategorie) {
        if (idCategorie == null) return null;
        List<Article> articles = articleRepo.findByIdCategorieOrderByValAsc(idCategorie).stream()
                .filter(a -> a.getPrixReference() != null && a.getPrixReference().compareTo(BigDecimal.ZERO) > 0)
                .filter(a -> a.getActif() == null || a.getActif())
                .toList();
        if (articles.size() < seuilMoyenne()) return null;
        BigDecimal sum = articles.stream().map(Article::getPrixReference).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(articles.size()), 2, RoundingMode.HALF_UP);
    }

    public PrixSuggestion proposerPourArticle(Article a) {
        if (a == null) return new PrixSuggestion(null, "AUCUNE", "A_VALIDER", "Article introuvable", null);
        if (a.getPrixReference() != null && a.getPrixReference().compareTo(BigDecimal.ZERO) >= 0) {
            return new PrixSuggestion(a.getPrixReference(), "CATALOGUE", "VALIDE_CATALOGUE",
                    "Prix de référence du catalogue" + (a.getSourcePrixReference() != null ? " (" + a.getSourcePrixReference() + ")" : ""),
                    a.getDateDernierPrix());
        }
        // Dernier prix connu dans l'historique
        List<HistoriquePrixArticle> hist = histPrixRepo.findByIdArticleOrderByDatePrixDescIdDesc(a.getId());
        for (HistoriquePrixArticle h : hist) {
            if (h.getPrixUnitaire() == null || h.getPrixUnitaire().compareTo(BigDecimal.ZERO) <= 0) continue;
            String source = switch (String.valueOf(h.getSource())) {
                case "BC" -> "DERNIER_BC";
                case "FACTURE" -> "DERNIERE_FACTURE";
                case "PROFORMA" -> "DERNIER_PROFORMA";
                default -> "DERNIER_PRIX";
            };
            return new PrixSuggestion(h.getPrixUnitaire(), source, "ESTIME_A_CONFIRMER",
                    "Dernier prix connu (" + h.getSource() + " du " + h.getDatePrix() + ") : à confirmer par le service achat",
                    h.getDatePrix());
        }
        // Moyenne de la catégorie
        if (a.getIdCategorie() != null) {
            BigDecimal moy = moyenneCategorie(a.getIdCategorie());
            if (moy != null) {
                String libelleCat = categorieRepo.findById(a.getIdCategorie()).map(CategorieArticle::getLibelle).orElse("catégorie");
                return new PrixSuggestion(moy, "MOYENNE_CATEGORIE", "ESTIME_A_CONFIRMER",
                        "Estimation par moyenne des articles valorisés de la catégorie « " + libelleCat + " » : à confirmer par le service achat",
                        LocalDateTime.now());
            }
        }
        return new PrixSuggestion(null, "AUCUNE", "A_VALIDER",
                "Aucun prix enregistré pour cet article : validation du prix par le service achat nécessaire", null);
    }

    public PrixSuggestion proposerPourNouveauProduit(String designation, Integer idCategorie, BigDecimal prixIndicatif) {
        if (prixIndicatif != null && prixIndicatif.compareTo(BigDecimal.ZERO) > 0) {
            return new PrixSuggestion(prixIndicatif, "SAISI_DEMANDEUR", "ESTIME_A_CONFIRMER",
                    "Prix indicatif saisi par le demandeur : à confirmer par le service achat", LocalDateTime.now());
        }
        if (idCategorie != null) {
            BigDecimal moy = moyenneCategorie(idCategorie);
            if (moy != null) {
                String libelleCat = categorieRepo.findById(idCategorie).map(CategorieArticle::getLibelle).orElse("catégorie");
                return new PrixSuggestion(moy, "MOYENNE_CATEGORIE", "ESTIME_A_CONFIRMER",
                        "Estimation par moyenne des articles valorisés de la catégorie « " + libelleCat + " » : à confirmer par le service achat",
                        LocalDateTime.now());
            }
        }
        return new PrixSuggestion(null, "AUCUNE", "A_VALIDER",
                "Aucune estimation disponible : le service achat doit confirmer le produit et son prix", null);
    }

    /**
     * Suggère des articles existants susceptibles de correspondre à une désignation libre (anti-doublon).
     */
    public List<Article> suggestionsDoublons(String designation) {
        String nq = normaliser(designation);
        if (nq.isEmpty()) return List.of();
        Set<String> qTokens = new HashSet<>(Arrays.asList(nq.split(" ")));
        List<Map.Entry<Article, Double>> scored = new ArrayList<>();
        for (Article a : articleRepo.findAll()) {
            if (Boolean.FALSE.equals(a.getActif())) continue;
            String na = a.getDesignationNormalisee() != null && !a.getDesignationNormalisee().isBlank()
                    ? a.getDesignationNormalisee() : normaliser(a.getVal());
            if (na.isEmpty()) continue;
            double score;
            if (na.equals(nq)) score = 1.0;
            else if (na.contains(nq) || nq.contains(na)) score = 0.85;
            else {
                Set<String> aTokens = new HashSet<>(Arrays.asList(na.split(" ")));
                long common = qTokens.stream().filter(aTokens::contains).count();
                score = (double) common / qTokens.size();
            }
            if (score >= 0.5) scored.add(Map.entry(a, score));
        }
        scored.sort((x, y) -> Double.compare(y.getValue(), x.getValue()));
        return scored.stream().limit(5).map(Map.Entry::getKey).toList();
    }
}
