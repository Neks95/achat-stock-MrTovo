package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "avoirFournisseur")
public class AvoirFournisseur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idBonDeRetour;

    private String numero;

    private java.time.LocalDate date;

    private java.math.BigDecimal montantHT;

    private java.math.BigDecimal montantTVA;

    private java.math.BigDecimal montantTTC;

    private String motif;

}
