package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "bonDeReceptionDetail")
public class BonDeReceptionDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idBR;

    private Integer idArticle;

    private Integer quantite;

    private Integer quantiteAcceptee;

    private Integer quantiteRefusee;

    private Integer idStatut;

}
