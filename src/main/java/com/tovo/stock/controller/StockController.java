package com.tovo.stock.controller;

import com.tovo.stock.entity.MvtStock;
import com.tovo.stock.entity.Stock;
import com.tovo.stock.repository.TypeMvtRepository;
import com.tovo.stock.repository.TypeStockRepository;
import com.tovo.stock.service.StockService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@Controller
public class StockController {
    private final StockService stockService;
    private final TypeStockRepository typeStockRepo;
    private final TypeMvtRepository typeMvtRepo;

    public StockController(StockService stockService, TypeStockRepository typeStockRepo,
                           TypeMvtRepository typeMvtRepo) {
        this.stockService = stockService;
        this.typeStockRepo = typeStockRepo;
        this.typeMvtRepo = typeMvtRepo;
    }

    @GetMapping("/stock")
    public String stock(@RequestParam(required = false) String q,
                        @RequestParam(required = false) Integer typeStockId,
                        @RequestParam(required = false) Integer typeMvtId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                        Model model) {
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
