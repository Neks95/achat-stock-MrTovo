package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.AuditLog;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.UtilisateurRepository;
import com.tovo.stock.service.AuditService;
import com.tovo.stock.service.LookupService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Controller
public class AuditController {

    private final AuditService auditService;
    private final UtilisateurRepository utilisateurRepo;
    private final LookupService lookup;

    public AuditController(AuditService auditService, UtilisateurRepository utilisateurRepo, LookupService lookup) {
        this.auditService = auditService;
        this.utilisateurRepo = utilisateurRepo;
        this.lookup = lookup;
    }

    @GetMapping("/audit")
    public String audit(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String action,
                        @RequestParam(required = false) String entite,
                        @RequestParam(required = false) Integer idUtilisateur,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "15") int size,
                        @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                        Model model, RedirectAttributes ra) {
        String role = lookup.roleVal(user.getIdRole());
        if (!auditService.peutConsulter(role)) {
            ra.addFlashAttribute("error", "Accès au journal d'audit réservé à la direction, aux chefs de département, au service achat et à la finance.");
            return "redirect:/";
        }
        Page<AuditLog> resultats = auditService.rechercher(q, action, entite, idUtilisateur, dateDebut, dateFin, page, size);
        model.addAttribute("resultats", resultats);
        model.addAttribute("actions", auditService.actionsDistinctes());
        model.addAttribute("entites", auditService.entitesDistinctes());
        List<Utilisateur> users = utilisateurRepo.findAll();
        users.sort(Comparator.comparing(Utilisateur::getEmail, Comparator.nullsLast(String::compareToIgnoreCase)));
        model.addAttribute("utilisateurs", users);
        model.addAttribute("q", q);
        model.addAttribute("action", action);
        model.addAttribute("entite", entite);
        model.addAttribute("idUtilisateur", idUtilisateur);
        model.addAttribute("dateDebut", dateDebut);
        model.addAttribute("dateFin", dateFin);
        model.addAttribute("size", size);
        return "audit-list";
    }
}
