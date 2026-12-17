package com.tovo.stock.service;

import com.tovo.stock.entity.DemandeAchat;
import com.tovo.stock.entity.Utilisateur;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * Règles d'accès applicatives (lecture et actions) par rôle et par périmètre.
 *
 * Principes métier :
 * - Direction Générale : accès complet.
 * - Service achat : DA, proformas, BC, BL, BR, factures (saisie), catalogue, stock, audit.
 * - Finance : DA (priorités), BC/BL/BR (rapprochement), factures, paiements, stock, tableau financier, audit.
 * - Magasinier : DA à vérifier, BC/BL/BR (réception/retour), stock.
 * - Chef de département / chef de service / représentant : DA de leur département uniquement.
 * - Employé simple : ses propres DA uniquement.
 */
@Service
public class AccesService {

    private static final List<String> ROLES_DA_GLOBAL = List.of("direction", "achat", "finance", "magasinier");
    private static final List<String> ROLES_DEPARTEMENT = List.of("chef_departement", "chef_service", "representant_departement");
    private static final List<String> ROLES_CREATION_DA = List.of("direction", "employee", "representant_departement", "chef_service", "chef_departement");
    private static final List<String> ROLES_BC = List.of("direction", "achat", "finance", "magasinier");
    private static final List<String> ROLES_BL_BR = List.of("direction", "achat", "finance", "magasinier");
    private static final List<String> ROLES_SAISIE_BC = List.of("direction", "achat");
    private static final List<String> ROLES_SAISIE_BL_BR = List.of("direction", "achat", "magasinier");
    private static final List<String> ROLES_FACTURE = List.of("direction", "finance", "achat");
    private static final List<String> ROLES_PAIEMENT = List.of("direction", "finance");
    private static final List<String> ROLES_PROFORMA = List.of("direction", "achat");
    private static final List<String> ROLES_STOCK = List.of("direction", "achat", "finance", "magasinier");

    private final LookupService lookup;

    public AccesService(LookupService lookup) {
        this.lookup = lookup;
    }

    public String role(Utilisateur user) {
        return user == null ? "" : lookup.roleVal(user.getIdRole());
    }

    public Integer departement(Utilisateur user) {
        if (user == null || user.getIdEmployee() == null) return null;
        return lookup.departementDeEmploye(user.getIdEmployee());
    }

    // ----- Demandes d'achat -----

    /** Rôles qui consultent toutes les DA (les autres sont limités à leur département ou à leurs propres DA). */
    public boolean peutVoirToutesDa(Utilisateur user) {
        return ROLES_DA_GLOBAL.contains(role(user));
    }

    public boolean peutVoirDa(Utilisateur user, DemandeAchat da) {
        if (user == null || da == null) return false;
        String r = role(user);
        if (ROLES_DA_GLOBAL.contains(r)) return true;
        if ("employee".equals(r)) return Objects.equals(da.getIdEmploye(), user.getIdEmployee());
        if (ROLES_DEPARTEMENT.contains(r)) return Objects.equals(departement(user), da.getIdDepartement());
        return false;
    }

    public boolean peutCreerDa(Utilisateur user) {
        return ROLES_CREATION_DA.contains(role(user));
    }

    public boolean peutValiderHierarchie(Utilisateur user, DemandeAchat da) {
        if (user == null || da == null) return false;
        if ("direction".equals(role(user))) return true;
        return "chef_departement".equals(role(user)) && Objects.equals(departement(user), da.getIdDepartement());
    }

    public boolean peutModifierPrioriteLivraison(Utilisateur user, DemandeAchat da) {
        if (user == null || da == null) return false;
        String r = role(user);
        return Objects.equals(da.getIdEmploye(), user.getIdEmployee()) || "achat".equals(r) || "direction".equals(r);
    }

    public boolean peutModifierPrioritePrix(Utilisateur user) {
        return ROLES_PAIEMENT.contains(role(user));
    }

    public boolean peutMedier(Utilisateur user) {
        return "direction".equals(role(user));
    }

    public boolean peutChoisirOffre(Utilisateur user) {
        return ROLES_PROFORMA.contains(role(user));
    }

    public boolean peutApprouver(Utilisateur user) {
        return "direction".equals(role(user));
    }

    public boolean peutGererStockDa(Utilisateur user) {
        return "direction".equals(role(user)) || "achat".equals(role(user)) || "magasinier".equals(role(user));
    }

    public boolean peutValiderAchat(Utilisateur user) {
        return ROLES_PROFORMA.contains(role(user));
    }

    // ----- Proformas / BC / BL / BR / Factures / Paiements / Stock -----

    public boolean peutVoirProformas(Utilisateur user) {
        return ROLES_PROFORMA.contains(role(user));
    }

    public boolean peutSaisirProforma(Utilisateur user) {
        return ROLES_PROFORMA.contains(role(user));
    }

    public boolean peutVoirBc(Utilisateur user) {
        return ROLES_BC.contains(role(user));
    }

    public boolean peutSaisirBc(Utilisateur user) {
        return ROLES_SAISIE_BC.contains(role(user));
    }

    public boolean peutVoirBl(Utilisateur user) {
        return ROLES_BL_BR.contains(role(user));
    }

    public boolean peutSaisirBl(Utilisateur user) {
        return ROLES_SAISIE_BL_BR.contains(role(user));
    }

    public boolean peutVoirBr(Utilisateur user) {
        return ROLES_BL_BR.contains(role(user));
    }

    public boolean peutSaisirBr(Utilisateur user) {
        return ROLES_SAISIE_BL_BR.contains(role(user));
    }

    public boolean peutVoirFactures(Utilisateur user) {
        return ROLES_FACTURE.contains(role(user));
    }

    public boolean peutSaisirFacture(Utilisateur user) {
        return ROLES_FACTURE.contains(role(user));
    }

    public boolean peutAutoriserExceptionFacture(Utilisateur user) {
        return ROLES_PAIEMENT.contains(role(user));
    }

    public boolean peutVoirPaiements(Utilisateur user) {
        return ROLES_PAIEMENT.contains(role(user));
    }

    public boolean peutSaisirPaiement(Utilisateur user) {
        return ROLES_PAIEMENT.contains(role(user));
    }

    public boolean peutVoirStock(Utilisateur user) {
        return ROLES_STOCK.contains(role(user));
    }
}
