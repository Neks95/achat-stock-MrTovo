package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "produitCandidat")
public class ProduitCandidat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idDemandeAchatDetail;

    private String designation;

    private String designationNormalisee;

    private String description;

    private String caracteristiques;

    private String referenceProduit;

    private String lienProduit;

    private Integer idCategorie;

    private String unite;

    private Integer quantite;

    private java.math.BigDecimal prixEstime;

    private String sourcePrixEstime;

    private String statut;

    private Integer idArticleCree;

    private Integer idValideurAchat;

    private java.time.LocalDateTime dateValidation;

    private String motif;

    private java.time.LocalDateTime dateCreation;

}
