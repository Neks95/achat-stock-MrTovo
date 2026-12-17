package com.tovo.stock.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class FinanceDashboard {

    // Filtres actifs
    private String periode;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private String granularite;
    private Integer idDepartement;
    private Integer idFournisseur;
    private String typeOperation;
    private int anneeBudget;
    private String libellePeriode;

    // Indicateurs clés (montants en Ar)
    private BigDecimal totalEngagements = BigDecimal.ZERO;   // BC HT
    private BigDecimal totalAchats = BigDecimal.ZERO;        // Factures TTC hors bloquées
    private BigDecimal totalAvoirs = BigDecimal.ZERO;        // Avoirs fournisseurs TTC
    private BigDecimal totalDepenses = BigDecimal.ZERO;      // Achats - avoirs
    private BigDecimal totalPaiements = BigDecimal.ZERO;     // Paiements effectués
    private BigDecimal paiementsEnAttente = BigDecimal.ZERO; // Reste à payer sur factures filtrées
    private long nbFactures;
    private long nbOperations;

    // Transactions détaillées
    private List<Operation> operations = new ArrayList<>();

    // Évolution par période
    private List<String> evolutionLabels = new ArrayList<>();
    private Map<String, List<BigDecimal>> evolutionSeries = new LinkedHashMap<>();

    // Dépenses par département + budget
    private List<DepartementStat> departements = new ArrayList<>();

    // Dépenses par fournisseur
    private List<FournisseurStat> fournisseurs = new ArrayList<>();

    // Payload JSON pour Chart.js
    private String chartJson;

    @Getter
    @Setter
    public static class Operation {
        private LocalDate date;
        private String type;          // ENGAGEMENT, FACTURE, PAIEMENT, AVOIR
        private String typeLibelle;
        private String reference;
        private String libelle;
        private Integer idDepartement;
        private String departement;
        private Integer idFournisseur;
        private String fournisseur;
        private BigDecimal montant;
        private String statut;
        private String badgeClass;
    }

    @Getter
    @Setter
    public static class DepartementStat {
        private Integer idDepartement;
        private String departement;
        private BigDecimal engagements = BigDecimal.ZERO;
        private BigDecimal depensesBrutes = BigDecimal.ZERO;
        private BigDecimal avoirs = BigDecimal.ZERO;
        private BigDecimal depensesNettes = BigDecimal.ZERO;
        private BigDecimal budget = BigDecimal.ZERO;
        private BigDecimal ecart = BigDecimal.ZERO;
        private double pourcentage;
        private String alerte;
    }

    @Getter
    @Setter
    public static class FournisseurStat {
        private Integer idFournisseur;
        private String fournisseur;
        private BigDecimal engage = BigDecimal.ZERO;
        private BigDecimal facture = BigDecimal.ZERO;
        private BigDecimal avoirs = BigDecimal.ZERO;
        private BigDecimal paye = BigDecimal.ZERO;
        private BigDecimal reste = BigDecimal.ZERO;
    }
}
