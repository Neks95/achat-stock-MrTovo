package com.tovo.stock.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class PrixSuggestion {
    private BigDecimal prix;
    private String source;
    private String statut;
    private String justification;
    private LocalDateTime dateReference;

    public PrixSuggestion() {}
    public PrixSuggestion(BigDecimal prix, String source, String statut, String justification, LocalDateTime dateReference) {
        this.prix = prix;
        this.source = source;
        this.statut = statut;
        this.justification = justification;
        this.dateReference = dateReference;
    }
}
