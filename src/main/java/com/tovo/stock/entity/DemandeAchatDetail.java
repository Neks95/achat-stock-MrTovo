package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "demandeAchatDetail")
public class DemandeAchatDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idDemandeAchat;

    private Integer idArticle;

    private Integer quantite;

    private Integer quantiteLivree;
    private String typeLigne;
    private String designation;
    private String description;
    private String caracteristiques;
    private String referenceProduit;
    private String lienProduit;
    private Integer idCategorie;
    private String unite;
    private java.math.BigDecimal prixUnitaireEstime;
    private String sourcePrix;
    private String prixStatut;
    private java.math.BigDecimal montantLigne;

}
