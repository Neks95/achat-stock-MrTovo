package com.tovo.stock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "mvtStock")
public class MvtStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer idTypeMvt;

    private Integer idArticle;

    private Integer idTypeStock;

    private java.time.LocalDateTime date;

    private Integer nbre;

    private String motif;

}
