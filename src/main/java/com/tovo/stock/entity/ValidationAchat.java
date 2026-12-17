package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "validationAchat")
public class ValidationAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idDemandeAchat;

    private Integer idDetail;

    private Integer idUtilisateur;

    private String action;

    private String ancienneValeur;

    private String nouvelleValeur;

    private String motif;

    private java.time.LocalDateTime date;

}
