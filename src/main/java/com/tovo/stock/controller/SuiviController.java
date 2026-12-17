package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.SuiviService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.SessionAttribute;

/**
 * Suivi en lecture seule de l'avancement des demandes d'achat visibles par l'utilisateur
 * (ses propres demandes pour un employé, celles de son département pour les chefs/représentants,
 * toutes pour les services achat, finance, magasinage et la direction).
 */
@Controller
public class SuiviController {

    private final SuiviService suiviService;

    public SuiviController(SuiviService suiviService) {
        this.suiviService = suiviService;
    }

    @GetMapping("/suivi")
    public String suivi(@SessionAttribute(name = SessionKeys.USER) Utilisateur user, Model model) {
        var demandes = suiviService.pourUtilisateur(user);
        model.addAttribute("demandes", demandes);
        model.addAttribute("total", demandes.size());
        model.addAttribute("nbEnCours", demandes.stream().filter(s -> "cours".equals(s.getCategorie())).count());
        model.addAttribute("nbEnExecution", demandes.stream().filter(s -> "execution".equals(s.getCategorie())).count());
        model.addAttribute("nbFacturation", demandes.stream().filter(s -> "facturation".equals(s.getCategorie())).count());
        model.addAttribute("nbTerminees", demandes.stream().filter(s -> "terminee".equals(s.getCategorie())).count());
        return "suivi-list";
    }
}
