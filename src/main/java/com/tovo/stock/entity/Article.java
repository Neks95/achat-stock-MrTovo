package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "article")
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String val;

    private String desce;
    private String codeArticle;
    private String designationNormalisee;
    private Integer idCategorie;
    private String unite;
    private String caracteristiques;
    private java.math.BigDecimal prixReference;
    private String sourcePrixReference;
    private java.time.LocalDateTime dateDernierPrix;
    private Boolean actif;

}
