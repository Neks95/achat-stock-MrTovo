package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.AuthService;
import com.tovo.stock.service.AuditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Controller
public class LoginController {

    private final AuthService authService;
    private final AuditService auditService;

    public LoginController(AuthService authService, AuditService auditService) {
        this.authService = authService;
        this.auditService = auditService;
    }

    @GetMapping("/login")
    public String loginPage(HttpSession session) {
        if (session.getAttribute(SessionKeys.USER) != null) return "redirect:/";
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam(required = false) String email,
                        @RequestParam(required = false) String mdp,
                        HttpSession session, Model model) {
        Optional<Utilisateur> opt = authService.login(email, mdp);
        if (opt.isEmpty()) {
            auditService.logConnexionEchec(email == null ? "" : email);
            model.addAttribute("error", "Email ou mot de passe incorrect.");
            model.addAttribute("email", email);
            return "login";
        }
        session.setAttribute(SessionKeys.USER, opt.get());
        Utilisateur u = opt.get();
        auditService.log(u, "CONNEXION", "Utilisateur", u.getId(), u.getEmail(),
                "Connexion réussie", null, null, "Session ouverte");
        return "redirect:/";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        Utilisateur u = (Utilisateur) session.getAttribute(SessionKeys.USER);
        if (u != null) {
            auditService.log(u, "DECONNEXION", "Utilisateur", u.getId(), u.getEmail(),
                    "Déconnexion", null, null, "Session fermée");
        }
        session.invalidate();
        return "redirect:/login";
    }
}
