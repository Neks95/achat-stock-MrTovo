package com.tovo.stock.service;

import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service utilitaire pour résoudre les libellés à partir des clés étrangères
 * (utilisé dans les contrôleurs et les templates Thymeleaf).
 */
@Service
public class LookupService {

    private final EmployeeRepository employeeRepo;
    private final DepartementRepository departementRepo;
    private final ServiceOrganisationRepository serviceRepo;
    private final PosteRepository posteRepo;
    private final ArticleRepository articleRepo;
    private final FournisseurRepository fournisseurRepo;
    private final RoleRepository roleRepo;
    private final PosteStatutRepository posteStatutRepo;
    private final EmployeeStatutRepository employeeStatutRepo;
    private final DemandeAchatStatutRepository daStatutRepo;
    private final ProformaStatutRepository proformaStatutRepo;
    private final BonDeCommandeStatutRepository bcStatutRepo;
    private final FactureStatutRepository factureStatutRepo;
    private final ReceptionStatutRepository receptionStatutRepo;
    private final TypePaiementRepository typePaiementRepo;
    private final TypeStockRepository typeStockRepo;
    private final TypeMvtRepository typeMvtRepo;
    private final TypePrioriteRepository typePrioriteRepo;
    private final HistoriqueStatutDaRepository histStatutRepo;
    private final ProformaDetailRepository proformaDetailRepo;
    private final FactureRepository factureRepo;
    private final PaiementRepository paiementRepo;
    private final BonDeReceptionDetailRepository brDetailRepo;
    private final BonDeRetourRepository retourRepo;
    private final BonDeReceptionRepository brRepo;
    private final BonDeCommandeRepository bcRepo;
    private final BonDeCommandeDetailRepository bcDetailRepo;
    private final UtilisateurRepository utilisateurRepo;
    private final CentreCoutRepository centreCoutRepo;

    public LookupService(EmployeeRepository employeeRepo, DepartementRepository departementRepo,
                         ServiceOrganisationRepository serviceRepo, PosteRepository posteRepo,
                         ArticleRepository articleRepo, FournisseurRepository fournisseurRepo,
                         RoleRepository roleRepo, PosteStatutRepository posteStatutRepo,
                         EmployeeStatutRepository employeeStatutRepo,
                         DemandeAchatStatutRepository daStatutRepo,
                         ProformaStatutRepository proformaStatutRepo,
                         BonDeCommandeStatutRepository bcStatutRepo,
                         FactureStatutRepository factureStatutRepo,
                         ReceptionStatutRepository receptionStatutRepo,
                         TypePaiementRepository typePaiementRepo,
                         TypeStockRepository typeStockRepo, TypeMvtRepository typeMvtRepo,
                         TypePrioriteRepository typePrioriteRepo,
                         HistoriqueStatutDaRepository histStatutRepo,
                         ProformaDetailRepository proformaDetailRepo,
                         FactureRepository factureRepo, PaiementRepository paiementRepo,
                         BonDeReceptionDetailRepository brDetailRepo,
                         BonDeRetourRepository retourRepo,
                         BonDeReceptionRepository brRepo,
                         BonDeCommandeRepository bcRepo,
                         BonDeCommandeDetailRepository bcDetailRepo,
                         UtilisateurRepository utilisateurRepo,
                         CentreCoutRepository centreCoutRepo) {
        this.employeeRepo = employeeRepo;
        this.departementRepo = departementRepo;
        this.serviceRepo = serviceRepo;
        this.posteRepo = posteRepo;
        this.articleRepo = articleRepo;
        this.fournisseurRepo = fournisseurRepo;
        this.roleRepo = roleRepo;
        this.posteStatutRepo = posteStatutRepo;
        this.employeeStatutRepo = employeeStatutRepo;
        this.daStatutRepo = daStatutRepo;
        this.proformaStatutRepo = proformaStatutRepo;
        this.bcStatutRepo = bcStatutRepo;
        this.factureStatutRepo = factureStatutRepo;
        this.receptionStatutRepo = receptionStatutRepo;
        this.typePaiementRepo = typePaiementRepo;
        this.typeStockRepo = typeStockRepo;
        this.typeMvtRepo = typeMvtRepo;
        this.typePrioriteRepo = typePrioriteRepo;
        this.histStatutRepo = histStatutRepo;
        this.proformaDetailRepo = proformaDetailRepo;
        this.factureRepo = factureRepo;
        this.paiementRepo = paiementRepo;
        this.brDetailRepo = brDetailRepo;
        this.retourRepo = retourRepo;
        this.brRepo = brRepo;
        this.bcRepo = bcRepo;
        this.bcDetailRepo = bcDetailRepo;
        this.utilisateurRepo = utilisateurRepo;
        this.centreCoutRepo = centreCoutRepo;
    }

    public String codeCentreCout(Integer id) {
        return centreCoutRepo.findById(id).map(CentreCout::getCode).orElse("-");
    }

    public String libelleCentreCout(Integer id) {
        return centreCoutRepo.findById(id).map(c -> c.getCode() + " — " + c.getLibelle()).orElse("-");
    }

    public String emailUtilisateur(Integer idUtilisateur) {
        return utilisateurRepo.findById(idUtilisateur).map(Utilisateur::getEmail).orElse("-");
    }

    public String roleUtilisateur(Integer idUtilisateur) {
        return utilisateurRepo.findById(idUtilisateur).map(u -> roleVal(u.getIdRole())).orElse("-");
    }

    /**
     * Indique si l'employé créateur d'un document dispose du rôle Direction Générale.
     * Utilisé pour la règle d'auto-approbation des demandes d'achat créées par la Direction.
     */
    public boolean estUtilisateurDirection(Integer idEmployee) {
        if (idEmployee == null) return false;
        return utilisateurRepo.findByIdEmployee(idEmployee)
                .map(u -> "direction".equals(roleVal(u.getIdRole())))
                .orElse(false);
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String formatDate(LocalDate d) {
        return d == null ? "-" : DATE_FMT.format(d);
    }

    public String formatDateTime(LocalDateTime d) {
        return d == null ? "-" : DATETIME_FMT.format(d);
    }

    public String fmtMontant(BigDecimal m) {
        if (m == null) return "-";
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(m.setScale(2, RoundingMode.HALF_UP)) + " Ar";
    }

    public String fmtMontantEntier(BigDecimal m) {
        if (m == null) return "-";
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        nf.setMaximumFractionDigits(0);
        return nf.format(m) + " Ar";
    }

    public String fmtScore(double score) {
        return String.format(Locale.FRANCE, "%.4f", score);
    }

    public BigDecimal sousTotal(BigDecimal prixUnitaire, Integer quantite) {
        if (prixUnitaire == null) return BigDecimal.ZERO;
        int q = quantite == null ? 0 : quantite;
        return prixUnitaire.multiply(BigDecimal.valueOf(q));
    }

    public String num(String prefix, Integer id) {
        return id == null ? "-" : prefix + String.format("%06d", id);
    }

    private <T> Map<Integer, T> map(List<T> list, Function<T, Integer> id) {
        return list.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }

    public Employee employe(Integer id) {
        return id == null ? null : employeeRepo.findById(id).orElse(null);
    }

    public String nomEmploye(Integer id) {
        Employee e = employe(id);
        return e == null ? "-" : e.getPrenom() + " " + e.getNom();
    }

    public String emailEmploye(Integer id) {
        Employee e = employe(id);
        return e == null ? "-" : e.getEmail();
    }

    public String matriculeEmploye(Integer id) {
        Employee e = employe(id);
        return e == null ? "-" : e.getMatricule();
    }

    public Integer departementDeEmploye(Integer idEmployee) {
        Employee e = employe(idEmployee);
        if (e == null) return null;
        Poste p = posteRepo.findById(e.getIdPoste()).orElse(null);
        if (p == null) return null;
        ServiceOrganisation s = serviceRepo.findById(p.getIdService()).orElse(null);
        return s == null ? null : s.getIdDepartement();
    }

    public String nomPoste(Integer id) {
        return posteRepo.findById(id).map(Poste::getNom).orElse("-");
    }

    public String nomService(Integer id) {
        return serviceRepo.findById(id).map(ServiceOrganisation::getNom).orElse("-");
    }

    public String nomDepartement(Integer id) {
        return departementRepo.findById(id).map(Departement::getNom).orElse("-");
    }

    public String nomArticle(Integer id) {
        return articleRepo.findById(id).map(Article::getVal).orElse("-");
    }

    public Article article(Integer id) {
        return id == null ? null : articleRepo.findById(id).orElse(null);
    }

    public String nomFournisseur(Integer id) {
        return fournisseurRepo.findById(id).map(Fournisseur::getNom).orElse("-");
    }

    public Fournisseur fournisseur(Integer id) {
        return id == null ? null : fournisseurRepo.findById(id).orElse(null);
    }

    public String roleVal(Integer id) {
        return roleRepo.findById(id).map(Role::getVal).orElse("");
    }

    public String roleLibelle(Integer id) {
        return roleRepo.findById(id).map(r -> r.getVal()).orElse("");
    }

    public String roleLisible(Integer idRole) {
        return switch (roleVal(idRole)) {
            case "direction" -> "Direction Générale";
            case "achat" -> "Service Achat";
            case "magasinier" -> "Magasinier";
            case "finance" -> "Finance";
            case "chef_departement" -> "Chef de Département";
            case "chef_service" -> "Chef de Service";
            case "representant_departement" -> "Représentant de Département";
            case "employee" -> "Employé";
            default -> roleVal(idRole);
        };
    }

    public String initiales(Integer idEmployee) {
        Employee e = employe(idEmployee);
        if (e == null) return "?";
        String p = e.getPrenom() == null || e.getPrenom().isBlank() ? "?" : e.getPrenom().substring(0, 1);
        String n = e.getNom() == null || e.getNom().isBlank() ? "" : e.getNom().substring(0, 1);
        return (p + n).toUpperCase();
    }

    public String valPosteStatut(Integer id) {
        return posteStatutRepo.findById(id).map(PosteStatut::getVal).orElse("");
    }

    public String valEmployeeStatut(Integer id) {
        return employeeStatutRepo.findById(id).map(EmployeeStatut::getVal).orElse("");
    }

    public String valDaStatut(Integer id) {
        return daStatutRepo.findById(id).map(DemandeAchatStatut::getVal).orElse("");
    }

    public String libelleDaStatut(Integer id) {
        return daStatutRepo.findById(id).map(s -> s.getVal() + " - " + s.getDesce()).orElse("");
    }

    public String valProformaStatut(Integer id) {
        return proformaStatutRepo.findById(id).map(ProformaStatut::getVal).orElse("");
    }

    public String valBcStatut(Integer id) {
        return bcStatutRepo.findById(id).map(BonDeCommandeStatut::getVal).orElse("");
    }

    public String valFactureStatut(Integer id) {
        return factureStatutRepo.findById(id).map(FactureStatut::getVal).orElse("");
    }

    public String valReceptionStatut(Integer id) {
        return receptionStatutRepo.findById(id).map(ReceptionStatut::getVal).orElse("");
    }

    public String libelleReceptionStatut(Integer id) {
        return receptionStatutRepo.findById(id).map(s -> s.getVal() + " - " + s.getDesce()).orElse("");
    }

    public String valTypePaiement(Integer id) {
        return typePaiementRepo.findById(id).map(TypePaiement::getVal).orElse("");
    }

    public String libelleTypePaiement(Integer id) {
        return typePaiementRepo.findById(id).map(s -> s.getVal() + " (" + s.getDesce() + ")").orElse("-");
    }

    public String valTypeStock(Integer id) {
        return typeStockRepo.findById(id).map(s -> s.getVal()).orElse("");
    }

    public String valTypeMvt(Integer id) {
        return typeMvtRepo.findById(id).map(s -> s.getVal()).orElse("");
    }

    public String libelleSourcePrix(String source) {
        if (source == null) return "-";
        return switch (source) {
            case "CATALOGUE" -> "Prix catalogue";
            case "DERNIER_BC" -> "Dernier BC";
            case "DERNIERE_FACTURE" -> "Dernière facture";
            case "DERNIER_PROFORMA" -> "Dernier proforma";
            case "DERNIER_PRIX" -> "Dernier prix";
            case "MOYENNE_CATEGORIE" -> "Estimation catégorie";
            case "SAISI_DEMANDEUR" -> "Prix indicatif saisi";
            case "VALIDE_ACHAT" -> "Prix validé achat";
            case "MANUEL" -> "Prix manuel";
            case "AUCUNE" -> "Aucun prix";
            default -> source;
        };
    }

    public String libellePrixStatut(String statut) {
        if (statut == null) return "-";
        return switch (statut) {
            case "VALIDE_CATALOGUE" -> "Prix catalogue validé";
            case "VALIDE_ACHAT" -> "Prix validé achat";
            case "ESTIME_A_CONFIRMER" -> "Estimation à confirmer";
            case "A_VALIDER" -> "Prix à valider";
            default -> statut;
        };
    }

    public String libelleStatutCandidat(String statut) {
        if (statut == null) return "-";
        return switch (statut) {
            case "EN_ATTENTE" -> "En attente";
            case "A_COMPLETER" -> "À compléter";
            case "VALIDE" -> "Validé";
            case "FUSIONNE" -> "Fusionné";
            case "REJETE" -> "Rejeté";
            default -> statut;
        };
    }

    public String valTypePriorite(Integer id) {
        return typePrioriteRepo.findById(id).map(s -> s.getVal()).orElse("");
    }

    // ---- Statut courant d'une DA ----
    public String statutActuelDaVal(Integer idDa) {
        return histStatutRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(h -> valDaStatut(h.getIdStatut())).orElse("");
    }

    public Integer statutActuelDaId(Integer idDa) {
        return histStatutRepo.findFirstByIdDemandeAchatOrderByDateDescIdDesc(idDa)
                .map(HistoriqueStatutDa::getIdStatut).orElse(null);
    }

    // ---- Totaux ----
    public BigDecimal totalProforma(Integer idProforma) {
        return proformaDetailRepo.findByIdProforma(idProforma).stream()
                .map(d -> d.getPrix().multiply(BigDecimal.valueOf(d.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Integer fournisseurDeBc(Integer idBC) {
        return bcRepo.findById(idBC).map(BonDeCommande::getIdFournisseur).orElse(null);
    }

    public Integer numBcStatutId(Integer idBC) {
        return bcRepo.findById(idBC).map(BonDeCommande::getIdStatut).orElse(null);
    }

    public Integer fournisseurDeBr(Integer idBR) {
        return brRepo.findById(idBR).flatMap(br -> bcRepo.findById(br.getIdBC()))
                .map(BonDeCommande::getIdFournisseur).orElse(null);
    }

    public Integer fournisseurDeFacture(Integer idFacture) {
        return factureRepo.findById(idFacture).flatMap(f -> brRepo.findById(f.getIdBR()))
                .flatMap(br -> bcRepo.findById(br.getIdBC()))
                .map(BonDeCommande::getIdFournisseur).orElse(null);
    }

    public String numeroFacture(Integer idFacture) {
        return factureRepo.findById(idFacture).map(Facture::getNumero).orElse("-");
    }

    public BigDecimal totalBC(Integer idBC) {
        return bcDetailRepo.findByIdBC(idBC).stream()
                .map(d -> d.getPrix().multiply(BigDecimal.valueOf(d.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalFacture(Integer idFacture) {
        return factureRepo.findById(idFacture).map(Facture::getMontantTTC).orElse(BigDecimal.ZERO);
    }

    public BigDecimal totalPaye(Integer idFacture) {
        return paiementRepo.findByIdFactureOrderByDateAscIdAsc(idFacture).stream()
                .map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal resteAPayer(Integer idFacture) {
        Facture f = factureRepo.findById(idFacture).orElse(null);
        if (f == null) return BigDecimal.ZERO;
        return f.getMontantTTC().subtract(totalPaye(idFacture));
    }

    public int quantiteRetourneeDetail(Integer idBRDetail) {
        return retourRepo.findByIdBRDetailOrderByDateDescIdDesc(idBRDetail).stream()
                .mapToInt(BonDeRetour::getQuantite).sum();
    }

    public int quantiteRecueBCArticle(Integer idBC, Integer idArticle) {
        int total = 0;
        for (BonDeReception br : brRepo.findByIdBCOrderByDateDescIdDesc(idBC)) {
            Optional<BonDeReceptionDetail> d = brDetailRepo.findByIdBRAndIdArticle(br.getId(), idArticle);
            if (d.isPresent()) total += d.get().getQuantite();
        }
        return total;
    }

    /**
     * Quantité acceptée nette reçue des fournisseurs pour un article d'une DA
     * (somme des quantités acceptées nettes des BR de tous les BC de la DA).
     */
    public int quantiteAccepteeFournisseurDaArticle(Integer idDa, Integer idArticle) {
        if (idDa == null || idArticle == null) return 0;
        int total = 0;
        for (BonDeCommande bc : bcRepo.findByIdDemandeAchatOrderByIdDesc(idDa)) {
            total += quantiteAccepteeBCArticle(bc.getId(), idArticle);
        }
        return total;
    }

    public int quantiteAccepteeBCArticle(Integer idBC, Integer idArticle) {
        int total = 0;
        for (BonDeReception br : brRepo.findByIdBCOrderByDateDescIdDesc(idBC)) {
            Optional<BonDeReceptionDetail> od = brDetailRepo.findByIdBRAndIdArticle(br.getId(), idArticle);
            if (od.isPresent()) {
                BonDeReceptionDetail d = od.get();
                int retours = retourRepo.findByIdBRDetailOrderByDateDescIdDesc(d.getId()).stream()
                        .mapToInt(BonDeRetour::getQuantite).sum();
                int retoursSurAcceptes = Math.max(0, retours - d.getQuantiteRefusee());
                total += Math.max(0, d.getQuantiteAcceptee() - retoursSurAcceptes);
            }
        }
        return total;
    }

    public int quantiteRetourneeBCArticle(Integer idBC, Integer idArticle) {
        int total = 0;
        for (BonDeReception br : brRepo.findByIdBCOrderByDateDescIdDesc(idBC)) {
            Optional<BonDeReceptionDetail> d = brDetailRepo.findByIdBRAndIdArticle(br.getId(), idArticle);
            if (d.isPresent()) {
                total += retourRepo.findByIdBRDetailOrderByDateDescIdDesc(d.get().getId()).stream()
                        .mapToInt(BonDeRetour::getQuantite).sum();
            }
        }
        return total;
    }

    public List<Article> articles() {
        return articleRepo.findAllByOrderByValAsc();
    }

    public List<Fournisseur> fournisseurs() {
        return fournisseurRepo.findAllByOrderByNomAsc();
    }
}
