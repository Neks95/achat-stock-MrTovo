package com.tovo.stock.dto;

import lombok.Getter;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Objets de liaison (formulaires HTML) regroupés dans une seule classe.
 */
public class Forms {

    @Getter @Setter
    public static class LigneDa {
        private String typeLigne;
        private Integer idArticle;
        private Integer quantite;
        private String designation;
        private String description;
        private String caracteristiques;
        private String referenceProduit;
        private String lienProduit;
        private Integer idCategorie;
        private String unite;
        private BigDecimal prixIndicatif;
    }

    @Getter @Setter
    public static class LigneCandidat {
        private Integer idCandidat;
        private Integer idDetail;
        private String designation;
        private String description;
        private String caracteristiques;
        private String referenceProduit;
        private String lienProduit;
        private Integer idCategorie;
        private String unite;
        private Integer quantite;
    }

    @Getter @Setter
    public static class CompleterForm {
        private List<LigneCandidat> candidats = new ArrayList<>();
    }

    @Getter @Setter
    public static class DaForm {
        private Integer idDepartement;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate dateSouhaitee;
        private BigDecimal montant;
        private Integer idCentreCout;
        private String justification;
        private List<LigneDa> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class LigneProforma {
        private Integer idArticle;
        private Integer quantite;
        private BigDecimal prix;
    }

    @Getter @Setter
    public static class ProformaForm {
        private Integer idDemandeAchat;
        private Integer idFournisseur;
        private Integer delaiLivraison;
        private Integer delaiPaiement;
        private List<LigneProforma> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class LignePrix {
        private Integer idArticle;
        private Integer quantite;
        private BigDecimal prix;
    }

    @Getter @Setter
    public static class BcForm {
        private Integer idDemandeAchat;
        private Integer idFournisseur;
        private Integer idProforma;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate date;
        private List<LignePrix> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class LigneQte {
        private Integer idArticle;
        private Integer quantite;
    }

    @Getter @Setter
    public static class BlForm {
        private Integer idBC;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate date;
        private List<LigneQte> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class LigneBr {
        private Integer idArticle;
        private Integer quantiteRecue;
        private Integer quantiteAcceptee;
    }

    @Getter @Setter
    public static class BrForm {
        private Integer idBC;
        private Integer idBL;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate date;
        private List<LigneBr> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class LigneFacture {
        private Integer idArticle;
        private Integer quantite;
        private BigDecimal prixUnitaire;
    }

    @Getter @Setter
    public static class FactureForm {
        private Integer idBR;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate date;
        private List<LigneFacture> lignes = new ArrayList<>();
    }

    @Getter @Setter
    public static class PaiementForm {
        private Integer idFacture;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate date;
        private BigDecimal montant;
        private Integer idTypePaiement;
    }
}
