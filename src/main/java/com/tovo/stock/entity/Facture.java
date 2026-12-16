package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "facture")
public class Facture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idBR;

    private String numero;

    private java.time.LocalDate date;

    private Integer idStatut;

    private java.math.BigDecimal montantHT;

    private java.math.BigDecimal montantTVA;

    private java.math.BigDecimal montantTTC;

    private java.math.BigDecimal tauxTVA;

    private Boolean valideeFinance;

    private String motifException;

    private Integer idValideurFinance;

    private java.time.LocalDateTime dateValidation;

}
