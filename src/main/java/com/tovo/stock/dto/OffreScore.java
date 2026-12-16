package com.tovo.stock.dto;

import com.tovo.stock.entity.Fournisseur;
import com.tovo.stock.entity.Proforma;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class OffreScore {
    private Proforma proforma;
    private Fournisseur fournisseur;
    private BigDecimal total;
    private Integer delaiLivraison;
    private Integer delaiPaiement;
    private double score;
    private boolean recommande;
    private boolean horsPriorite;
    private BigDecimal ecartPrix;
    private Integer ecartLivraison;
    private Integer ecartPaiement;
    private String alertes;
}
