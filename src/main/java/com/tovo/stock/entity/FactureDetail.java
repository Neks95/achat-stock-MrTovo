package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "factureDetail")
public class FactureDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idFacture;

    private Integer idArticle;

    private Integer quantite;

    private java.math.BigDecimal prixHT;

    private java.math.BigDecimal prixTVA;

    private java.math.BigDecimal prixTTC;

}
