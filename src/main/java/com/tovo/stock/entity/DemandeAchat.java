package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "demandeAchat")
public class DemandeAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idEmploye;

    private Integer idDepartement;

    private java.time.LocalDate dateSouhaitee;

    private java.math.BigDecimal montant;

    private Integer idCentreCout;

    private String justification;

    private java.time.LocalDateTime dateCreation;

}
