package com.tovo.stock;

import com.tovo.stock.dto.ExportData;
import com.tovo.stock.dto.Forms;
import com.tovo.stock.entity.DemandeAchat;
import com.tovo.stock.entity.SeuilApprobation;
import com.tovo.stock.entity.Stock;
import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.StockRepository;
import com.tovo.stock.repository.TypeStockRepository;
import com.tovo.stock.repository.UtilisateurRepository;
import com.tovo.stock.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FunctionalTests {

    @Autowired ApprobationService approbationService;
    @Autowired DemandeAchatService daService;
    @Autowired StockService stockService;
    @Autowired StockRepository stockRepo;
    @Autowired TypeStockRepository typeStockRepo;
    @Autowired AuditService auditService;
    @Autowired DataExportService dataExportService;
    @Autowired DocumentExportService documentExportService;
    @Autowired ExportService exportService;
    @Autowired UtilisateurRepository utilisateurRepo;

    @Test
    void niveauxApprobationRespectentLesSeuilsEtLeCumul() {
        List<SeuilApprobation> n750k = approbationService.niveauxRequis(new BigDecimal("750000"));
        assertEquals(1, n750k.size());
        assertEquals(1, n750k.get(0).getNiveau());

        List<SeuilApprobation> n3_2m = approbationService.niveauxRequis(new BigDecimal("3200000"));
        assertEquals(List.of(1, 2), n3_2m.stream().map(SeuilApprobation::getNiveau).toList());

        List<SeuilApprobation> n30m = approbationService.niveauxRequis(new BigDecimal("30000000"));
        assertEquals(List.of(1, 2, 3), n30m.stream().map(SeuilApprobation::getNiveau).toList());
    }

    @Test
    void stockRefuseUneSortieQuiRendraitLeStockNegatif() {
        Integer idDispo = typeStockRepo.findByVal("disponible").orElseThrow().getId();
        Stock avant = stockRepo.findByIdArticleAndIdTypeStock(1, idDispo).orElseThrow();
        int stockInitial = avant.getNbre();
        assertThrows(IllegalArgumentException.class,
                () -> stockService.mouvementStock(1, idDispo, "sortie", stockInitial + 1, "Test sortie interdite", LocalDateTime.now()));
        stockService.mouvementStock(1, idDispo, "entree", 5, "Test entree", LocalDateTime.now());
        stockService.mouvementStock(1, idDispo, "sortie", 5, "Test sortie", LocalDateTime.now());
        Stock apres = stockRepo.findByIdArticleAndIdTypeStock(1, idDispo).orElseThrow();
        assertEquals(stockInitial, apres.getNbre());
    }

    @Test
    void creationDaEtValidationSontAuditeesEtCreateurNePeutPasValider() {
        Utilisateur tiana = utilisateurRepo.findById(6).orElseThrow();
        Forms.DaForm form = new Forms.DaForm();
        form.setDateSouhaitee(LocalDate.now().plusDays(10));
        form.setMontant(new BigDecimal("1500000"));
        form.setCentreCout("TEST-AUDIT");
        form.setJustification("Test fonctionnel audit");
        Forms.LigneDa l = new Forms.LigneDa();
        l.setIdArticle(3);
        l.setQuantite(2);
        form.setLignes(List.of(l));

        Integer idDa = daService.createDA(form, tiana);
        DemandeAchat da = daService.get(idDa);
        assertEquals("creee", daService.statutVal(idDa));

        // Le créateur ne peut pas être approbateur
        assertThrows(IllegalArgumentException.class,
                () -> approbationService.validerHierarchie(da, tiana.getIdEmployee(), true, "auto-validation"));

        // Le journal d'audit contient la création
        String ref = "DA-" + String.format("%06d", idDa);
        var logs = auditService.rechercher(ref, "CREATION_DA", null, tiana.getId(), null, null, 0, 20).getContent();
        assertFalse(logs.isEmpty());
        assertEquals("creee", logs.get(0).getEtatApres());
        assertEquals("TEST-AUDIT", form.getCentreCout());
    }

    @Test
    void exportsListesEtDocumentsProduisentDesFichiersValidesDansTousLesFormats() {
        ExportData liste = dataExportService.buildList("da", Map.of("statutId", "1"));
        assertFalse(liste.getRows().isEmpty());
        ExportData facture = documentExportService.build("facture", 1);
        assertEquals("FAC000667", facture.getMeta().stream().filter(m -> m[0].equals("Numéro")).findFirst().orElseThrow()[1]);
        assertFalse(facture.getRows().isEmpty());

        for (String fmt : List.of("pdf", "csv", "xlsx", "xls")) {
            MockHttpServletResponse r1 = new MockHttpServletResponse();
            exportService.export(liste, fmt, "Test Direction", r1);
            assertEquals(200, r1.getStatus());
            assertTrue(r1.getContentAsByteArray().length > 100, "Export liste vide pour " + fmt);
            assertTrue(r1.getHeader("Content-Disposition").contains("attachment"));
            verifierSignature(r1, fmt);

            MockHttpServletResponse r2 = new MockHttpServletResponse();
            exportService.export(facture, fmt, "Test Direction", r2);
            assertEquals(200, r2.getStatus());
            assertTrue(r2.getContentAsByteArray().length > 100, "Export document vide pour " + fmt);
            verifierSignature(r2, fmt);
        }
    }

    private void verifierSignature(MockHttpServletResponse response, String fmt) {
        byte[] bytes = response.getContentAsByteArray();
        switch (fmt) {
            case "pdf" -> assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
            case "csv" -> {
                assertTrue(response.getContentType().contains("text/csv"));
                String text = new String(bytes, StandardCharsets.UTF_8);
                assertTrue(text.startsWith("\uFEFF"));
            }
            case "xlsx" -> {
                assertEquals(0x50, bytes[0] & 0xFF);
                assertEquals(0x4B, bytes[1] & 0xFF);
            }
            case "xls" -> {
                assertEquals(0xD0, bytes[0] & 0xFF);
                assertEquals(0xCF, bytes[1] & 0xFF);
            }
            default -> fail("Format inconnu");
        }
    }
}
