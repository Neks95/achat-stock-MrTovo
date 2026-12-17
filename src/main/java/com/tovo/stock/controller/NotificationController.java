package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.entity.Notification;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    private boolean lienInterne(String lien) {
        return lien != null && lien.startsWith("/") && !lien.startsWith("//")
                && !lien.contains("\r") && !lien.contains("\n");
    }

    @GetMapping("/notifications")
    public String list(@RequestParam(required = false, defaultValue = "toutes") String filtre,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       Model model) {
        List<Notification> toutes = notificationService.lister(user);
        List<Notification> affichees = "non_lues".equals(filtre) ? notificationService.nonLues(user) : toutes;
        long nonLues = notificationService.compterNonLues(user);
        model.addAttribute("notifications", affichees);
        model.addAttribute("nonLues", nonLues);
        model.addAttribute("total", toutes.size());
        model.addAttribute("filtre", filtre);
        return "notification-list";
    }

    @PostMapping("/notifications/{id}/lire")
    public String lire(@PathVariable Integer id,
                       @RequestParam(required = false) String retour,
                       @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                       RedirectAttributes ra) {
        Notification n = notificationService.marquerLue(id, user);
        if (n == null) {
            ra.addFlashAttribute("error", "Notification introuvable.");
            return "redirect:/notifications";
        }
        if (lienInterne(retour)) {
            return "redirect:" + retour;
        }
        if (lienInterne(n.getLien())) {
            return "redirect:" + n.getLien();
        }
        return "redirect:/notifications";
    }

    @PostMapping("/notifications/tout-lire")
    public String toutLire(@SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                           RedirectAttributes ra) {
        notificationService.toutMarquerLues(user);
        ra.addFlashAttribute("success", "Toutes les notifications ont été marquées comme lues.");
        return "redirect:/notifications";
    }
}
