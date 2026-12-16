package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "parametre")
public class Parametre {
    @Id
    private String cle;
    private String valeur;
    private String desce;
}
