package com.tovo.stock.config;

import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.AccesService;
import com.tovo.stock.service.AuditService;
import com.tovo.stock.service.NotificationService;
import com.tovo.stock.service.LookupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {
    private final LookupService lookupService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final AccesService accesService;

    public GlobalModelAdvice(LookupService lookupService, AuditService auditService,
                             NotificationService notificationService, AccesService accesService) {
        this.lookupService = lookupService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.accesService = accesService;
    }

    @ModelAttribute("notificationsNonLues")
    public long notificationsNonLues(HttpSession session) {
        Utilisateur u = (Utilisateur) session.getAttribute(SessionKeys.USER);
        return u == null ? 0 : notificationService.compterNonLues(u);
    }

    @ModelAttribute("uri")
    public String uri(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("canAudit")
    public boolean canAudit(HttpSession session) {
        Utilisateur u = (Utilisateur) session.getAttribute(SessionKeys.USER);
        return u != null && auditService.peutConsulter(lookupService.roleVal(u.getIdRole()));
    }

    @ModelAttribute("lookup")
    public LookupService lookup() {
        return lookupService;
    }

    @ModelAttribute("currentUser")
    public Utilisateur currentUser(HttpSession session) {
        return (Utilisateur) session.getAttribute(SessionKeys.USER);
    }

    @ModelAttribute("roleVal")
    public String roleVal(HttpSession session) {
        Utilisateur u = (Utilisateur) session.getAttribute(SessionKeys.USER);
        return u == null ? "" : lookupService.roleVal(u.getIdRole());
    }

    private Utilisateur current(HttpSession session) {
        return (Utilisateur) session.getAttribute(SessionKeys.USER);
    }

    @ModelAttribute("canProforma")
    public boolean canProforma(HttpSession session) {
        return accesService.peutVoirProformas(current(session));
    }

    @ModelAttribute("canBc")
    public boolean canBc(HttpSession session) {
        return accesService.peutVoirBc(current(session));
    }

    @ModelAttribute("canBl")
    public boolean canBl(HttpSession session) {
        return accesService.peutVoirBl(current(session));
    }

    @ModelAttribute("canBr")
    public boolean canBr(HttpSession session) {
        return accesService.peutVoirBr(current(session));
    }

    @ModelAttribute("canFacture")
    public boolean canFacture(HttpSession session) {
        return accesService.peutVoirFactures(current(session));
    }

    @ModelAttribute("canPaiement")
    public boolean canPaiement(HttpSession session) {
        return accesService.peutVoirPaiements(current(session));
    }

    @ModelAttribute("canStock")
    public boolean canStock(HttpSession session) {
        return accesService.peutVoirStock(current(session));
    }
}
