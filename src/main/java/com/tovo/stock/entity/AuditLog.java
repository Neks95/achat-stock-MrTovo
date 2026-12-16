package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "auditLog")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private LocalDateTime dateAction;
    private Integer idUtilisateur;
    private Integer idEmploye;
    private String roleVal;
    private String action;
    private String entite;
    private Integer idEntite;
    private String reference;
    private String libelle;
    private String etatAvant;
    private String etatApres;
    private String details;
}
