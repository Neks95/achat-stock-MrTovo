package com.tovo.stock.controller;

import com.tovo.stock.config.SessionKeys;
import com.tovo.stock.dto.ExportData;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.service.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@Controller
public class ExportController {

    private final DataExportService dataExportService;
    private final DocumentExportService documentExportService;
    private final ExportService exportService;
    private final AuditService auditService;
    private final LookupService lookup;
    private final DemandeAchatService daService;
    private final AccesService acces;

    public ExportController(DataExportService dataExportService, DocumentExportService documentExportService,
                            ExportService exportService, AuditService auditService, LookupService lookup,
                            DemandeAchatService daService, AccesService acces) {
        this.dataExportService = dataExportService;
        this.documentExportService = documentExportService;
        this.exportService = exportService;
        this.auditService = auditService;
        this.lookup = lookup;
        this.daService = daService;
        this.acces = acces;
    }

    private boolean peutExporterListe(String type, Utilisateur user) {
        return switch (type) {
            case "audit" -> auditService.peutConsulter(lookup.roleVal(user.getIdRole()));
            case "da" -> acces.peutVoirToutesDa(user);
            case "proforma" -> acces.peutVoirProformas(user);
            case "bc" -> acces.peutVoirBc(user);
            case "bl" -> acces.peutVoirBl(user);
            case "br" -> acces.peutVoirBr(user);
            case "facture" -> acces.peutVoirFactures(user);
            case "paiement" -> acces.peutVoirPaiements(user);
            case "stock", "mouvements" -> acces.peutVoirStock(user);
            default -> true;
        };
    }

    private boolean peutExporterDocument(String type, Integer id, Utilisateur user) {
        return switch (type) {
            case "da" -> acces.peutVoirDa(user, daService.get(id));
            case "proforma" -> acces.peutVoirProformas(user);
            case "bc" -> acces.peutVoirBc(user);
            case "bl" -> acces.peutVoirBl(user);
            case "br" -> acces.peutVoirBr(user);
            case "facture" -> acces.peutVoirFactures(user);
            case "paiement" -> acces.peutVoirPaiements(user);
            default -> true;
        };
    }

    private String userLabel(Utilisateur user) {
        if (user == null) return "";
        return lookup.nomEmploye(user.getIdEmployee()) + " (" + lookup.roleVal(user.getIdRole()) + ")";
    }

    @GetMapping("/export/list/{type}")
    public void exportList(@PathVariable String type,
                           @RequestParam(defaultValue = "pdf") String format,
                           @RequestParam Map<String, String> params,
                           @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                           HttpServletResponse response) throws IOException {
        if (!peutExporterListe(type, user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Export non autorisé pour votre rôle.");
            return;
        }
        try {
            ExportData data = dataExportService.buildList(type, params);
            exportService.export(data, format, userLabel(user), response);
        } catch (IllegalArgumentException e) {
            if (!response.isCommitted()) response.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }
    }

    @GetMapping("/export/document/{type}/{id}")
    public void exportDocument(@PathVariable String type, @PathVariable Integer id,
                               @RequestParam(defaultValue = "pdf") String format,
                               @SessionAttribute(name = SessionKeys.USER) Utilisateur user,
                               HttpServletResponse response) throws IOException {
        try {
            if (!peutExporterDocument(type, id, user)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Export non autorisé pour votre rôle.");
                return;
            }
            ExportData data = documentExportService.build(type, id);
            exportService.export(data, format, userLabel(user), response);
        } catch (IllegalArgumentException e) {
            if (!response.isCommitted()) response.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }
}
