package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "bonDeCommande")
public class BonDeCommande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idDemandeAchat;

    private Integer idFournisseur;

    private Integer idProforma;

    private Integer idStatut;

    private java.time.LocalDate date;

}
