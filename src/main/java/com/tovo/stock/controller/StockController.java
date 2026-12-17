package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.MvtStock;
import com.tovo.stock.entity.Stock;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.TypeMvtRepository;
import com.tovo.stock.repository.TypeStockRepository;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.StockService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
public class StockController {
    private final StockService stockService;
    private final TypeStockRepository typeStockRepo;
    private final TypeMvtRepository typeMvtRepo;
    private final AccesService acces;

    public StockController(StockService stockService, TypeStockRepository typeStockRepo,
                           TypeMvtRepository typeMvtRepo, AccesService acces) {
        this.stockService = stockService;
        this.typeStockRepo = typeStockRepo;
        this.typeMvtRepo = typeMvtRepo;
        this.acces = acces;
    }

    @GetMapping("/stock")
    public String stock(@RequestParam(required = false) String q,
                        @RequestParam(required = false) Integer typeStockId,
                        @RequestParam(required = false) Integer typeMvtId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        if (!acces.peutVoirStock(user)) {
            ra.addFlashAttribute("error", "La consultation de l'état du stock est réservée au magasinage, au service achat, à la finance et à la direction.");
            return "redirect:/";
        }
        List<Stock> stocks = stockService.rechercherStocks(q, typeStockId);
        List<MvtStock> mouvements = stockService.rechercherMouvements(q, typeStockId, typeMvtId, dateDebut, dateFin);
        model.addAttribute("stocks", stocks);
        model.addAttribute("mouvements", mouvements);
        model.addAttribute("typeStocks", typeStockRepo.findAll());
        model.addAttribute("typeMvts", typeMvtRepo.findAll());
        model.addAttribute("q", q);
        model.addAttribute("typeStockId", typeStockId);
        model.addAttribute("typeMvtId", typeMvtId);
        model.addAttribute("dateDebut", dateDebut);
        model.addAttribute("dateFin", dateFin);
        return "stock-list";
    }
}
