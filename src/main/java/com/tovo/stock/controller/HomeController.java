package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.*;
import com.tovo.stock.repository.*;
import com.tovo.stock.service.AuditService;
import com.tovo.stock.service.DemandeAchatService;
import com.tovo.stock.service.LookupService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.util.*;

@Controller
public class HomeController {

    private final DemandeAchatRepository daRepo;
    private final BonDeCommandeRepository bcRepo;
    private final FactureRepository factureRepo;
    private final ArticleRepository articleRepo;
    private final StockRepository stockRepo;
    private final TypeStockRepository typeStockRepo;
    private final PaiementRepository paiementRepo;
    private final DemandeAchatService daService;
    private final AuditService auditService;
    private final LookupService lookup;

    public HomeController(DemandeAchatRepository daRepo, BonDeCommandeRepository bcRepo,
                          FactureRepository factureRepo, ArticleRepository articleRepo,
                          StockRepository stockRepo, TypeStockRepository typeStockRepo,
                          PaiementRepository paiementRepo, DemandeAchatService daService,
                          AuditService auditService, LookupService lookup) {
        this.daRepo = daRepo;
        this.bcRepo = bcRepo;
        this.factureRepo = factureRepo;
        this.articleRepo = articleRepo;
        this.stockRepo = stockRepo;
        this.typeStockRepo = typeStockRepo;
        this.paiementRepo = paiementRepo;
        this.daService = daService;
        this.auditService = auditService;
        this.lookup = lookup;
    }

    @GetMapping("/")
    public String dashboard(Model model, HttpSession session) {
        model.addAttribute("nbDa", daRepo.count());
        model.addAttribute("nbBc", bcRepo.count());
        model.addAttribute("nbFactures", factureRepo.count());
        model.addAttribute("nbArticles", articleRepo.count());
        model.addAttribute("dernieresDa", daService.rechercher(null, null, null, 0, 6).getContent());

        Map<String, Long> daParStatut = new LinkedHashMap<>();
        for (String s : List.of("creee", "en_validation_achat", "a_completer", "validee_achat", "validee", "soumise", "approuvee", "fini", "rejetee")) daParStatut.put(s, 0L);
        for (DemandeAchat da : daRepo.findAll()) {
            String st = lookup.statutActuelDaVal(da.getId());
            daParStatut.merge(st, 1L, Long::sum);
        }
        model.addAttribute("daParStatut", daParStatut);
        model.addAttribute("daEnAttente", daParStatut.getOrDefault("creee", 0L) + daParStatut.getOrDefault("en_validation_achat", 0L)
                + daParStatut.getOrDefault("a_completer", 0L) + daParStatut.getOrDefault("validee_achat", 0L)
                + daParStatut.getOrDefault("validee", 0L) + daParStatut.getOrDefault("soumise", 0L));

        long nbFacturesNonReglees = 0;
        BigDecimal resteTotal = BigDecimal.ZERO;
        for (Facture f : factureRepo.findAll()) {
            BigDecimal paye = paiementRepo.findByIdFactureOrderByDateAscIdAsc(f.getId()).stream()
                    .map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal reste = f.getMontantTTC().subtract(paye);
            if (reste.compareTo(BigDecimal.ZERO) > 0) {
                nbFacturesNonReglees++;
                resteTotal = resteTotal.add(reste);
            }
        }
        model.addAttribute("nbFacturesNonReglees", nbFacturesNonReglees);
        model.addAttribute("resteTotal", resteTotal);

        Integer idDispo = typeStockRepo.findByVal("disponible").map(TypeStock::getId).orElse(1);
        List<Stock> stocks = stockRepo.findAll().stream()
                .filter(s -> s.getIdTypeStock().equals(idDispo))
                .sorted(Comparator.comparing(Stock::getNbre))
                .toList();
        List<Stock> alertes = new ArrayList<>();
        for (Stock s : stocks) {
            if (s.getNbre() <= 5) alertes.add(s);
        }
        model.addAttribute("alertesStock", alertes);
        model.addAttribute("nombreAlertes", alertes.size());

        Utilisateur u = (Utilisateur) session.getAttribute(SessionKeys.USER);
        if (u != null && auditService.peutConsulter(lookup.roleVal(u.getIdRole()))) {
            model.addAttribute("dernieresAudit", auditService.rechercher(null, null, null, null, null, null, 0, 5).getContent());
        }
        return "dashboard";
    }
}
