package com.tovo.stock.service;

import com.tovo.stock.dto.SuiviDemande;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Construit le suivi en lecture seule des demandes d'achat visibles par un utilisateur :
 * statut de la DA, étape d'avancement et documents liés (BC, BL, BR, factures).
 */
@Service
public class SuiviService {

    private final DemandeAchatRepository daRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeLivraisonRepository blRepo;
    private final BonDeReceptionRepository brRepo;
    private final FactureRepository factureRepo;
    private final LookupService lookup;
    private final AccesService acces;

    public SuiviService(DemandeAchatRepository daRepo, BonDeCommandeRepository bcRepo,
                        BonDeLivraisonRepository blRepo, BonDeReceptionRepository brRepo,
                        FactureRepository factureRepo, LookupService lookup, AccesService acces) {
        this.daRepo = daRepo;
        this.bcRepo = bcRepo;
        this.blRepo = blRepo;
        this.brRepo = brRepo;
        this.factureRepo = factureRepo;
        this.lookup = lookup;
        this.acces = acces;
    }

    public SuiviDemande build(DemandeAchat da) {
        SuiviDemande s = new SuiviDemande();
        s.setDa(da);
        String statut = lookup.statutActuelDaVal(da.getId());
        s.setStatutDa(statut);

        List<BonDeCommande> bcs = bcRepo.findByIdDemandeAchatOrderByIdDesc(da.getId());
        List<BonDeLivraison> bls = new ArrayList<>();
        List<BonDeReception> brs = new ArrayList<>();
        List<Facture> factures = new ArrayList<>();
        for (BonDeCommande bc : bcs) {
            bls.addAll(blRepo.findByIdBCOrderByDateDescIdDesc(bc.getId()));
            List<BonDeReception> brBc = brRepo.findByIdBCOrderByDateDescIdDesc(bc.getId());
            brs.addAll(brBc);
            for (BonDeReception br : brBc) {
                factures.addAll(factureRepo.findByIdBROrderByIdDesc(br.getId()));
            }
        }
        s.setBcs(bcs);
        s.setBls(bls);
        s.setBrs(brs);
        s.setFactures(factures);

        int progression;
        String etape;
        if ("rejetee".equals(statut)) {
            progression = 0;
            etape = "Rejetée";
        } else if ("fini".equals(statut)) {
            progression = 100;
            etape = "Clôturée";
        } else if (!factures.isEmpty()) {
            boolean toutesPayees = factures.stream()
                    .allMatch(f -> "payee".equals(lookup.valFactureStatut(f.getIdStatut())));
            boolean bloquee = factures.stream()
                    .anyMatch(f -> "bloquee".equals(lookup.valFactureStatut(f.getIdStatut())));
            if (toutesPayees) {
                progression = 95;
                etape = "Facture payée";
            } else if (bloquee) {
                progression = 72;
                etape = "Facture à contrôler";
            } else {
                progression = 80;
                etape = "Facturée";
            }
        } else if (!brs.isEmpty()) {
            progression = 60;
            etape = "Réceptionnée";
        } else if (!bls.isEmpty()) {
            progression = 45;
            etape = "En cours de livraison";
        } else if (!bcs.isEmpty()) {
            progression = 35;
            etape = "Bon de commande émis";
        } else if ("approuvee".equals(statut)) {
            progression = 30;
            etape = "Approuvée, bon de commande à émettre";
        } else if ("soumise".equals(statut)) {
            progression = 27;
            etape = "Offre choisie, approbation en attente";
        } else if ("validee".equals(statut)) {
            progression = 24;
            etape = "Validée, consultation fournisseurs";
        } else if ("en_validation_achat".equals(statut) || "a_completer".equals(statut)
                || "validee_achat".equals(statut)) {
            progression = 18;
            etape = "Validation achat en cours";
        } else {
            progression = 12;
            etape = "Créée, validation hiérarchique en attente";
        }
        s.setEtape(etape);
        s.setProgression(progression);
        String categorie;
        if ("rejetee".equals(statut) || "fini".equals(statut) || progression >= 95) {
            categorie = "terminee";
        } else if (progression < 35) {
            categorie = "cours";
        } else if (!factures.isEmpty() || progression >= 80) {
            categorie = "facturation";
        } else {
            categorie = "execution";
        }
        s.setCategorie(categorie);
        return s;
    }

    public List<SuiviDemande> pourUtilisateur(Utilisateur user) {
        return daRepo.findAll().stream()
                .filter(da -> acces.peutVoirDa(user, da))
                .sorted(Comparator.comparing(DemandeAchat::getDateCreation, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(DemandeAchat::getId, Comparator.reverseOrder()))
                .map(this::build)
                .toList();
    }
}
