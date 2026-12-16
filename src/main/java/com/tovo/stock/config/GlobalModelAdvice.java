package com.tovo.stock.config;

import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.AuditService;
import com.tovo.stock.service.LookupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {
    private final LookupService lookupService;
    private final AuditService auditService;

    public GlobalModelAdvice(LookupService lookupService, AuditService auditService) {
        this.lookupService = lookupService;
        this.auditService = auditService;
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
}
