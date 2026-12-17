package com.tovo.stock.service;

import com.tovo.stock.dto.Forms;
import com.tovo.stock.dto.PrixSuggestion;
import com.tovo.stock.entity.Article;
import com.tovo.stock.entity.DemandeAchatDetail;
import com.tovo.stock.entity.ProduitCandidat;
import com.tovo.stock.repository.ArticleRepository;
import com.tovo.stock.repository.ProduitCandidatRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ProduitCandidatService {

    private final ProduitCandidatRepository candidatRepo;
    private final ArticleRepository articleRepo;
    private final PrixEstimationService prixEstimationService;

    public ProduitCandidatService(ProduitCandidatRepository candidatRepo, ArticleRepository articleRepo,
                                  PrixEstimationService prixEstimationService) {
        this.candidatRepo = candidatRepo;
        this.articleRepo = articleRepo;
        this.prixEstimationService = prixEstimationService;
    }

    public Optional<Article> trouverArticleParDesignation(String designation) {
        String norm = PrixEstimationService.normaliser(designation);
        if (norm.isEmpty()) return Optional.empty();
        return articleRepo.findByDesignationNormalisee(norm);
    }

    public ProduitCandidat creerCandidat(DemandeAchatDetail detail, Forms.LigneDa ligne, PrixSuggestion suggestion) {
        ProduitCandidat c = new ProduitCandidat();
        c.setIdDemandeAchatDetail(detail.getId());
        c.setDesignation(ligne.getDesignation().trim());
        c.setDesignationNormalisee(PrixEstimationService.normaliser(ligne.getDesignation()));
        c.setDescription(ligne.getDescription());
        c.setCaracteristiques(ligne.getCaracteristiques());
        c.setReferenceProduit(ligne.getReferenceProduit());
        c.setLienProduit(ligne.getLienProduit());
        c.setIdCategorie(ligne.getIdCategorie());
        c.setUnite(ligne.getUnite() != null && !ligne.getUnite().isBlank() ? ligne.getUnite().trim() : "pièce");
        c.setQuantite(ligne.getQuantite());
        c.setPrixEstime(suggestion != null ? suggestion.getPrix() : null);
        c.setSourcePrixEstime(suggestion != null ? suggestion.getSource() : null);
        c.setStatut("EN_ATTENTE");
        c.setDateCreation(LocalDateTime.now());
        return candidatRepo.save(c);
    }

    public ProduitCandidat get(Integer id) {
        return candidatRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Produit candidat introuvable."));
    }

    public ProduitCandidat parDetail(Integer idDetail) {
        return candidatRepo.findByIdDemandeAchatDetail(idDetail).orElse(null);
    }

    public List<Article> suggestions(String designation) {
        return prixEstimationService.suggestionsDoublons(designation);
    }

    public List<ProduitCandidat> enAttente() {
        return candidatRepo.findByStatutInOrderByIdDesc(List.of("EN_ATTENTE", "A_COMPLETER"));
    }
}
