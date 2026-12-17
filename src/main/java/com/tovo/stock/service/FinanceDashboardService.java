package com.tovo.stock.service;

import com.tovo.stock.dto.FinanceDashboard;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.util.JsonUtil;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Calcule toutes les statistiques du tableau de bord financier à partir des données réelles :
 * bons de commande (engagements), factures (achats), avoirs, paiements, budgets par département.
 */
@Service
public class FinanceDashboardService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> TYPES = List.of("ENGAGEMENT", "FACTURE", "PAIEMENT", "AVOIR");

    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final DemandeAchatRepository daRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final FactureRepository factureRepo;
    private final PaiementRepository paiementRepo;
    private final AvoirFournisseurRepository avoirRepo;
    private final FournisseurRepository fournisseurRepo;
    private final DepartementRepository departementRepo;
    private final BudgetDepartementRepository budgetRepo;
    private final LookupService lookup;

    public FinanceDashboardService(BonDeCommandeRepository bcRepo, BonDeCommandeDetailRepository bcDetailRepo,
                                   DemandeAchatRepository daRepo, BonDeReceptionRepository brRepo,
                                   BonDeReceptionDetailRepository brDetailRepo, BonDeRetourRepository retourRepo,
                                   FactureRepository factureRepo, PaiementRepository paiementRepo,
                                   AvoirFournisseurRepository avoirRepo, FournisseurRepository fournisseurRepo,
                                   DepartementRepository departementRepo, BudgetDepartementRepository budgetRepo,
                                   LookupService lookup) {
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.daRepo = daRepo;
        this.brRepo = brRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.factureRepo = factureRepo;
        this.paiementRepo = paiementRepo;
        this.avoirRepo = avoirRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.departementRepo = departementRepo;
        this.budgetRepo = budgetRepo;
        this.lookup = lookup;
    }

    private static BigDecimal maxZero(BigDecimal v) {
        return v == null || v.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : v;
    }

    public FinanceDashboard buildDashboard(String periode, LocalDate dateDebut, LocalDate dateFin,
                                           String granularite, Integer filterDept, Integer filterSupplier,
                                           String typeOperation) {
        FinanceDashboard d = new FinanceDashboard();
        String periodeNorm = (periode == null || periode.isBlank()) ? "annee" : periode.trim().toLowerCase();
        String g = (granularite == null || granularite.isBlank()) ? "mois" : granularite.trim().toLowerCase();
        if (!List.of("jour", "mois", "trimestre", "semestre", "annee").contains(g)) g = "mois";
        String type = (typeOperation == null || typeOperation.isBlank()) ? null : typeOperation.trim().toUpperCase();
        if (type != null && !TYPES.contains(type)) type = null;

        LocalDate today = LocalDate.now();
        LocalDate start = null, end = null;
        switch (periodeNorm) {
            case "jour" -> { start = today; end = today; }
            case "mois" -> { start = today.withDayOfMonth(1); end = today.with(TemporalAdjusters.lastDayOfMonth()); }
            case "trimestre" -> {
                int q = (today.getMonthValue() - 1) / 3;
                start = LocalDate.of(today.getYear(), q * 3 + 1, 1);
                end = start.plusMonths(3).minusDays(1);
            }
            case "semestre" -> {
                int m = today.getMonthValue() <= 6 ? 1 : 7;
                start = LocalDate.of(today.getYear(), m, 1);
                end = start.plusMonths(6).minusDays(1);
            }
            case "annee" -> { start = LocalDate.of(today.getYear(), 1, 1); end = LocalDate.of(today.getYear(), 12, 31); }
            case "personnalise" -> {
                start = dateDebut; end = dateFin;
                if (start != null && end != null && start.isAfter(end)) { LocalDate tmp = start; start = end; end = tmp; }
            }
            default -> periodeNorm = "tout";
        }
        d.setPeriode(periodeNorm);
        d.setDateDebut(periodeNorm.equals("personnalise") ? start : dateDebut);
        d.setDateFin(periodeNorm.equals("personnalise") ? end : dateFin);
        d.setGranularite(g);
        d.setIdDepartement(filterDept);
        d.setIdFournisseur(filterSupplier);
        d.setTypeOperation(type);
        d.setLibellePeriode(start == null && end == null ? "Toutes périodes"
                : (start != null && end != null ? "Du " + DF.format(start) + " au " + DF.format(end) : "Période filtrée"));
        int anneeBudget = start != null ? start.getYear() : today.getYear();
        d.setAnneeBudget(anneeBudget);

        // ---- Référentiels et chaînes de documents ----
        Map<Integer, BonDeCommande> bcById = new HashMap<>();
        for (BonDeCommande bc : bcRepo.findAll()) bcById.put(bc.getId(), bc);
        Map<Integer, DemandeAchat> daById = new HashMap<>();
        for (DemandeAchat da : daRepo.findAll()) daById.put(da.getId(), da);
        Map<Integer, BonDeReception> brById = new HashMap<>();
        for (BonDeReception br : brRepo.findAll()) brById.put(br.getId(), br);
        Map<Integer, BonDeReceptionDetail> brDetailById = new HashMap<>();
        for (BonDeReceptionDetail det : brDetailRepo.findAll()) brDetailById.put(det.getId(), det);
        Map<Integer, BonDeRetour> retourById = new HashMap<>();
        for (BonDeRetour r : retourRepo.findAll()) retourById.put(r.getId(), r);
        Map<Integer, Fournisseur> fournisseurs = new HashMap<>();
        for (Fournisseur f : fournisseurRepo.findAll()) fournisseurs.put(f.getId(), f);
        Map<Integer, Departement> departements = new HashMap<>();
        for (Departement dept : departementRepo.findAll()) departements.put(dept.getId(), dept);
        Map<Integer, BigDecimal> totalBcById = new HashMap<>();
        for (BonDeCommandeDetail det : bcDetailRepo.findAll()) {
            BigDecimal m = det.getPrix().multiply(BigDecimal.valueOf(det.getQuantite()));
            totalBcById.merge(det.getIdBC(), m, BigDecimal::add);
        }
        Map<Integer, Facture> factureById = new HashMap<>();
        Map<Integer, BigDecimal> totalPayeFacture = new HashMap<>();
        for (Facture f : factureRepo.findAll()) factureById.put(f.getId(), f);
        for (Paiement p : paiementRepo.findAll()) {
            totalPayeFacture.merge(p.getIdFacture(), p.getMontant(), BigDecimal::add);
        }

        // ---- Construction des opérations financières ----
        List<FinanceDashboard.Operation> allOps = new ArrayList<>();
        for (BonDeCommande bc : bcById.values()) {
            DemandeAchat da = daById.get(bc.getIdDemandeAchat());
            Integer deptId = da != null ? da.getIdDepartement() : null;
            BigDecimal montant = totalBcById.getOrDefault(bc.getId(), BigDecimal.ZERO);
            String statut = lookup.valBcStatut(bc.getIdStatut());
            FinanceDashboard.Operation op = new FinanceDashboard.Operation();
            op.setDate(bc.getDate());
            op.setType("ENGAGEMENT");
            op.setTypeLibelle("Engagement (BC)");
            op.setReference(lookup.num("BC-", bc.getId()));
            op.setLibelle("Bon de commande — " + lookup.nomFournisseur(bc.getIdFournisseur()));
            op.setIdDepartement(deptId);
            op.setDepartement(deptId != null ? lookup.nomDepartement(deptId) : "-");
            op.setIdFournisseur(bc.getIdFournisseur());
            op.setFournisseur(lookup.nomFournisseur(bc.getIdFournisseur()));
            op.setMontant(montant);
            op.setStatut(statut);
            op.setBadgeClass("badge-" + statut);
            allOps.add(op);
        }
        for (Facture f : factureById.values()) {
            BonDeReception br = brById.get(f.getIdBR());
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            DemandeAchat da = bc != null ? daById.get(bc.getIdDemandeAchat()) : null;
            Integer deptId = da != null ? da.getIdDepartement() : null;
            Integer fournisseurId = bc != null ? bc.getIdFournisseur() : null;
            String statut = lookup.valFactureStatut(f.getIdStatut());
            FinanceDashboard.Operation op = new FinanceDashboard.Operation();
            op.setDate(f.getDate());
            op.setType("FACTURE");
            op.setTypeLibelle("Facture fournisseur");
            op.setReference(f.getNumero());
            op.setLibelle("Facture — " + (fournisseurId != null ? lookup.nomFournisseur(fournisseurId) : "-"));
            op.setIdDepartement(deptId);
            op.setDepartement(deptId != null ? lookup.nomDepartement(deptId) : "-");
            op.setIdFournisseur(fournisseurId);
            op.setFournisseur(fournisseurId != null ? lookup.nomFournisseur(fournisseurId) : "-");
            op.setMontant(f.getMontantTTC());
            op.setStatut(statut);
            op.setBadgeClass("badge-" + statut);
            allOps.add(op);
        }
        for (Paiement paiement : paiementRepo.findAll()) {
            Facture f = factureById.get(paiement.getIdFacture());
            if (f == null) continue;
            BonDeReception br = brById.get(f.getIdBR());
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            DemandeAchat da = bc != null ? daById.get(bc.getIdDemandeAchat()) : null;
            Integer deptId = da != null ? da.getIdDepartement() : null;
            Integer fournisseurId = bc != null ? bc.getIdFournisseur() : null;
            FinanceDashboard.Operation op = new FinanceDashboard.Operation();
            op.setDate(paiement.getDate());
            op.setType("PAIEMENT");
            op.setTypeLibelle("Paiement / décaissement");
            op.setReference(lookup.num("PAY-", paiement.getId()) + " / " + f.getNumero());
            op.setLibelle("Paiement " + lookup.valTypePaiement(paiement.getIdTypePaiement()) + " — " + f.getNumero());
            op.setIdDepartement(deptId);
            op.setDepartement(deptId != null ? lookup.nomDepartement(deptId) : "-");
            op.setIdFournisseur(fournisseurId);
            op.setFournisseur(fournisseurId != null ? lookup.nomFournisseur(fournisseurId) : "-");
            op.setMontant(paiement.getMontant());
            op.setStatut(lookup.valTypePaiement(paiement.getIdTypePaiement()));
            op.setBadgeClass("badge-approuvee");
            allOps.add(op);
        }
        for (AvoirFournisseur av : avoirRepo.findAll()) {
            BonDeRetour ret = retourById.get(av.getIdBonDeRetour());
            BonDeReceptionDetail det = ret != null ? brDetailById.get(ret.getIdBRDetail()) : null;
            BonDeReception br = det != null ? brById.get(det.getIdBR()) : null;
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            DemandeAchat da = bc != null ? daById.get(bc.getIdDemandeAchat()) : null;
            Integer deptId = da != null ? da.getIdDepartement() : null;
            Integer fournisseurId = bc != null ? bc.getIdFournisseur() : null;
            FinanceDashboard.Operation op = new FinanceDashboard.Operation();
            op.setDate(av.getDate());
            op.setType("AVOIR");
            op.setTypeLibelle("Avoir fournisseur");
            op.setReference(av.getNumero());
            op.setLibelle("Avoir fournisseur — " + av.getMotif());
            op.setIdDepartement(deptId);
            op.setDepartement(deptId != null ? lookup.nomDepartement(deptId) : "-");
            op.setIdFournisseur(fournisseurId);
            op.setFournisseur(fournisseurId != null ? lookup.nomFournisseur(fournisseurId) : "-");
            op.setMontant(av.getMontantTTC().negate());
            op.setStatut("VALIDE");
            op.setBadgeClass("badge-approuvee");
            allOps.add(op);
        }

        // ---- Filtre période / département / fournisseur (sans type) ----
        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;
        final Integer deptFilter = filterDept;
        final Integer supplierFilter = filterSupplier;
        final String typeFilter = type;
        List<FinanceDashboard.Operation> filteredOps = allOps.stream()
                .filter(o -> inPeriod(o.getDate(), rangeStart, rangeEnd))
                .filter(o -> deptFilter == null || Objects.equals(deptFilter, o.getIdDepartement()))
                .filter(o -> supplierFilter == null || Objects.equals(supplierFilter, o.getIdFournisseur()))
                .filter(o -> typeFilter == null || typeFilter.equals(o.getType()))
                .sorted(Comparator.comparing(FinanceDashboard.Operation::getDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(FinanceDashboard.Operation::getReference, Comparator.nullsLast(String::compareTo)))
                .toList();
        d.setOperations(filteredOps);
        d.setNbOperations(filteredOps.size());

        // ---- Indicateurs & agrégats (période / département / fournisseur) ----
        List<Facture> facturesScope = new ArrayList<>();
        for (Facture f : factureById.values()) {
            String st = lookup.valFactureStatut(f.getIdStatut());
            if ("bloquee".equals(st)) continue;
            BonDeReception br = brById.get(f.getIdBR());
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            if (bc == null) continue;
            DemandeAchat da = daById.get(bc.getIdDemandeAchat());
            Integer deptId = da != null ? da.getIdDepartement() : null;
            if (!scope(f.getDate(), deptId, bc.getIdFournisseur(), start, end, filterDept, filterSupplier)) continue;
            facturesScope.add(f);
        }

        BigDecimal engagements = BigDecimal.ZERO;
        for (BonDeCommande bc : bcById.values()) {
            DemandeAchat da = daById.get(bc.getIdDemandeAchat());
            Integer deptId = da != null ? da.getIdDepartement() : null;
            if (!scope(bc.getDate(), deptId, bc.getIdFournisseur(), start, end, filterDept, filterSupplier)) continue;
            engagements = engagements.add(totalBcById.getOrDefault(bc.getId(), BigDecimal.ZERO));
        }
        BigDecimal achats = facturesScope.stream().map(Facture::getMontantTTC).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal enAttente = BigDecimal.ZERO;
        for (Facture f : facturesScope) {
            enAttente = enAttente.add(maxZero(f.getMontantTTC().subtract(totalPayeFacture.getOrDefault(f.getId(), BigDecimal.ZERO))));
        }
        BigDecimal avoirs = BigDecimal.ZERO;
        for (AvoirFournisseur av : avoirRepo.findAll()) {
            BonDeRetour ret = retourById.get(av.getIdBonDeRetour());
            BonDeReceptionDetail det = ret != null ? brDetailById.get(ret.getIdBRDetail()) : null;
            BonDeReception br = det != null ? brById.get(det.getIdBR()) : null;
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            if (bc == null) continue;
            DemandeAchat da = daById.get(bc.getIdDemandeAchat());
            Integer deptId = da != null ? da.getIdDepartement() : null;
            if (!scope(av.getDate(), deptId, bc.getIdFournisseur(), start, end, filterDept, filterSupplier)) continue;
            avoirs = avoirs.add(av.getMontantTTC());
        }
        BigDecimal paiements = BigDecimal.ZERO;
        for (Paiement p : paiementRepo.findAll()) {
            Facture f = factureById.get(p.getIdFacture());
            if (f == null) continue;
            BonDeReception br = brById.get(f.getIdBR());
            BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
            if (bc == null) continue;
            DemandeAchat da = daById.get(bc.getIdDemandeAchat());
            Integer deptId = da != null ? da.getIdDepartement() : null;
            if (!scope(p.getDate(), deptId, bc.getIdFournisseur(), start, end, filterDept, filterSupplier)) continue;
            paiements = paiements.add(p.getMontant());
        }
        d.setTotalEngagements(engagements);
        d.setTotalAchats(achats);
        d.setTotalAvoirs(avoirs);
        d.setTotalDepenses(achats.subtract(avoirs));
        d.setTotalPaiements(paiements);
        d.setPaiementsEnAttente(enAttente);
        d.setNbFactures(facturesScope.size());

        // ---- Évolution par période (tous filtres, y compris type) ----
        Map<String, Map<String, BigDecimal>> agg = new TreeMap<>();
        for (FinanceDashboard.Operation op : filteredOps) {
            if (op.getDate() == null) continue;
            String key = periodKey(op.getDate(), g);
            agg.computeIfAbsent(key, k -> new HashMap<>()).merge(op.getType(), op.getMontant(), BigDecimal::add);
        }
        List<String> labels = new ArrayList<>(agg.keySet());
        Map<String, List<BigDecimal>> series = new LinkedHashMap<>();
        for (String t : TYPES) {
            List<BigDecimal> values = new ArrayList<>();
            for (String label : labels) {
                values.add(agg.get(label).getOrDefault(t, BigDecimal.ZERO));
            }
            series.put(t, values);
        }
        d.setEvolutionLabels(labels);
        d.setEvolutionSeries(series);

        // ---- Dépenses par département + budget prévisionnel ----
        Map<Integer, BigDecimal> budgets = new HashMap<>();
        for (BudgetDepartement b : budgetRepo.findByAnneeOrderByIdDepartementAsc(anneeBudget)) {
            budgets.put(b.getIdDepartement(), b.getMontantPrevisionnel());
        }
        List<Departement> depts = departementRepo.findAllByOrderByNomAsc();
        List<FinanceDashboard.DepartementStat> deptStats = new ArrayList<>();
        for (Departement dept : depts) {
            if (filterDept != null && !filterDept.equals(dept.getId())) continue;
            FinanceDashboard.DepartementStat st = new FinanceDashboard.DepartementStat();
            st.setIdDepartement(dept.getId());
            st.setDepartement(dept.getNom());
            BigDecimal eng = BigDecimal.ZERO;
            for (BonDeCommande bc : bcById.values()) {
                if (bc.getIdDemandeAchat() != null) {
                    DemandeAchat da = daById.get(bc.getIdDemandeAchat());
                    if (da == null || !Objects.equals(da.getIdDepartement(), dept.getId())) continue;
                    if (!scope(bc.getDate(), dept.getId(), bc.getIdFournisseur(), start, end, null, filterSupplier)) continue;
                    eng = eng.add(totalBcById.getOrDefault(bc.getId(), BigDecimal.ZERO));
                }
            }
            BigDecimal brut = BigDecimal.ZERO;
            for (Facture f : facturesScope) {
                BonDeReception br = brById.get(f.getIdBR());
                BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
                DemandeAchat da = bc != null ? daById.get(bc.getIdDemandeAchat()) : null;
                if (da != null && Objects.equals(da.getIdDepartement(), dept.getId())) brut = brut.add(f.getMontantTTC());
            }
            BigDecimal av = BigDecimal.ZERO;
            for (AvoirFournisseur a : avoirRepo.findAll()) {
                BonDeRetour ret = retourById.get(a.getIdBonDeRetour());
                BonDeReceptionDetail det = ret != null ? brDetailById.get(ret.getIdBRDetail()) : null;
                BonDeReception br = det != null ? brById.get(det.getIdBR()) : null;
                BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
                DemandeAchat da = bc != null ? daById.get(bc.getIdDemandeAchat()) : null;
                if (da == null || !Objects.equals(da.getIdDepartement(), dept.getId())) continue;
                if (!scope(a.getDate(), dept.getId(), bc.getIdFournisseur(), start, end, null, filterSupplier)) continue;
                av = av.add(a.getMontantTTC());
            }
            BigDecimal net = brut.subtract(av);
            BigDecimal budget = budgets.getOrDefault(dept.getId(), BigDecimal.ZERO);
            st.setEngagements(eng);
            st.setDepensesBrutes(brut);
            st.setAvoirs(av);
            st.setDepensesNettes(net);
            st.setBudget(budget);
            st.setEcart(budget.subtract(net));
            double pct = budget.compareTo(BigDecimal.ZERO) > 0
                    ? net.multiply(new BigDecimal("100")).divide(budget, 2, RoundingMode.HALF_UP).doubleValue()
                    : (net.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0);
            st.setPourcentage(pct);
            st.setAlerte(pct > 100 ? "Dépassement" : (pct >= 80 ? "À surveiller" : "OK"));
            deptStats.add(st);
        }
        d.setDepartements(deptStats);

        // ---- Dépenses par fournisseur ----
        List<FinanceDashboard.FournisseurStat> fournStats = new ArrayList<>();
        for (Fournisseur fo : fournisseurRepo.findAllByOrderByNomAsc()) {
            if (filterSupplier != null && !filterSupplier.equals(fo.getId())) continue;
            FinanceDashboard.FournisseurStat st = new FinanceDashboard.FournisseurStat();
            st.setIdFournisseur(fo.getId());
            st.setFournisseur(fo.getNom());
            BigDecimal eng = BigDecimal.ZERO;
            for (BonDeCommande bc : bcById.values()) {
                if (!Objects.equals(bc.getIdFournisseur(), fo.getId())) continue;
                DemandeAchat da = daById.get(bc.getIdDemandeAchat());
                Integer deptId = da != null ? da.getIdDepartement() : null;
                if (!scope(bc.getDate(), deptId, fo.getId(), start, end, filterDept, null)) continue;
                eng = eng.add(totalBcById.getOrDefault(bc.getId(), BigDecimal.ZERO));
            }
            BigDecimal fact = BigDecimal.ZERO;
            BigDecimal paye = BigDecimal.ZERO;
            for (Facture f : facturesScope) {
                BonDeReception br = brById.get(f.getIdBR());
                BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
                if (bc == null || !Objects.equals(bc.getIdFournisseur(), fo.getId())) continue;
                fact = fact.add(f.getMontantTTC());
                paye = paye.add(totalPayeFacture.getOrDefault(f.getId(), BigDecimal.ZERO));
            }
            BigDecimal av = BigDecimal.ZERO;
            for (AvoirFournisseur a : avoirRepo.findAll()) {
                BonDeRetour ret = retourById.get(a.getIdBonDeRetour());
                BonDeReceptionDetail det = ret != null ? brDetailById.get(ret.getIdBRDetail()) : null;
                BonDeReception br = det != null ? brById.get(det.getIdBR()) : null;
                BonDeCommande bc = br != null ? bcById.get(br.getIdBC()) : null;
                if (bc == null || !Objects.equals(bc.getIdFournisseur(), fo.getId())) continue;
                DemandeAchat da = daById.get(bc.getIdDemandeAchat());
                Integer deptId = da != null ? da.getIdDepartement() : null;
                if (!scope(a.getDate(), deptId, fo.getId(), start, end, filterDept, null)) continue;
                av = av.add(a.getMontantTTC());
            }
            st.setEngage(eng);
            st.setFacture(fact);
            st.setAvoirs(av);
            st.setPaye(paye);
            st.setReste(maxZero(fact.subtract(av).subtract(paye)));
            boolean actif = eng.signum() != 0 || fact.signum() != 0 || av.signum() != 0 || paye.signum() != 0;
            if (actif || (filterSupplier != null && filterSupplier.equals(fo.getId()))) fournStats.add(st);
        }
        fournStats.sort(Comparator.comparing(FinanceDashboard.FournisseurStat::getFacture).reversed());
        d.setFournisseurs(fournStats);

        // ---- Payload JSON pour Chart.js ----
        Map<String, Object> evolution = new LinkedHashMap<>();
        evolution.put("labels", labels);
        evolution.put("series", series);
        Map<String, Object> deptChart = new LinkedHashMap<>();
        deptChart.put("labels", deptStats.stream().map(FinanceDashboard.DepartementStat::getDepartement).toList());
        deptChart.put("depenses", deptStats.stream().map(FinanceDashboard.DepartementStat::getDepensesNettes).toList());
        deptChart.put("budgets", deptStats.stream().map(FinanceDashboard.DepartementStat::getBudget).toList());
        Map<String, Object> fournChart = new LinkedHashMap<>();
        fournChart.put("labels", fournStats.stream().map(FinanceDashboard.FournisseurStat::getFournisseur).toList());
        fournChart.put("engage", fournStats.stream().map(FinanceDashboard.FournisseurStat::getEngage).toList());
        fournChart.put("facture", fournStats.stream().map(FinanceDashboard.FournisseurStat::getFacture).toList());
        fournChart.put("paye", fournStats.stream().map(FinanceDashboard.FournisseurStat::getPaye).toList());
        fournChart.put("reste", fournStats.stream().map(FinanceDashboard.FournisseurStat::getReste).toList());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("evolution", evolution);
        payload.put("departements", deptChart);
        payload.put("fournisseurs", fournChart);
        d.setChartJson(JsonUtil.toJson(payload));
        return d;
    }

    private boolean scope(LocalDate date, Integer deptId, Integer supplierId, LocalDate start, LocalDate end,
                          Integer filterDept, Integer filterSupplier) {
        if (!inPeriod(date, start, end)) return false;
        if (filterDept != null && !Objects.equals(filterDept, deptId)) return false;
        if (filterSupplier != null && !Objects.equals(filterSupplier, supplierId)) return false;
        return true;
    }

    private boolean inPeriod(LocalDate date, LocalDate start, LocalDate end) {
        if (date == null) return start == null && end == null;
        if (start != null && date.isBefore(start)) return false;
        if (end != null && date.isAfter(end)) return false;
        return true;
    }

    private String periodKey(LocalDate date, String granularite) {
        return switch (granularite) {
            case "jour" -> date.toString();
            case "trimestre" -> date.getYear() + "-T" + ((date.getMonthValue() - 1) / 3 + 1);
            case "semestre" -> date.getYear() + "-S" + (date.getMonthValue() <= 6 ? 1 : 2);
            case "annee" -> String.valueOf(date.getYear());
            default -> String.format("%04d-%02d", date.getYear(), date.getMonthValue());
        };
    }
}
