package com.tovo.stock.dto;

import com.tovo.stock.entity.BonDeCommande;
import com.tovo.stock.entity.BonDeLivraison;
import com.tovo.stock.entity.BonDeReception;
import com.tovo.stock.entity.DemandeAchat;
import com.tovo.stock.entity.Facture;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Vue synthétique en lecture seule de l'avancement d'une demande d'achat
 * et des documents aval qui y sont rattachés (BC, BL, BR, factures).
 */
@Getter
@Setter
public class SuiviDemande {
    private DemandeAchat da;
    private String statutDa;
    private String etape;
    private String categorie;
    private int progression;
    private List<BonDeCommande> bcs = new ArrayList<>();
    private List<BonDeLivraison> bls = new ArrayList<>();
    private List<BonDeReception> brs = new ArrayList<>();
    private List<Facture> factures = new ArrayList<>();
}
