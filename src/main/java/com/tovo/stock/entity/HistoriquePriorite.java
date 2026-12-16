package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "historiquePriorite")
public class HistoriquePriorite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idDemande;

    private Integer idEmployee;

    private Integer idType;

    private java.time.LocalDateTime date;

    private String valeur;

}
