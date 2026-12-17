package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "historiquePrixArticle")
public class HistoriquePrixArticle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idArticle;

    private java.math.BigDecimal prixUnitaire;

    private String devise;

    private String source;

    private String typeDocumentSource;

    private Integer idDocumentSource;

    private Integer idFournisseur;

    private java.time.LocalDateTime datePrix;

    private String statut;

    private Integer idValideur;

    private java.time.LocalDateTime dateValidation;

    private String motif;

}
