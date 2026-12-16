package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "employee")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String nom;

    private String prenom;

    private String matricule;

    private String email;

    private String telephone;

    private java.time.LocalDate dateEmbauche;

    private java.math.BigDecimal salaire;

    private Integer idPoste;

    private Integer idStatut;

}
