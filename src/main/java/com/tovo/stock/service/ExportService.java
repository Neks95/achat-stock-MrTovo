package com.tovo.stock.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.*;
import com.tovo.stock.dto.ExportData;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Génération des exports CSV, Excel (.xlsx/.xls) et PDF professionnels.
 */
@Service
public class ExportService {

    private static final Color PRIMARY = new Color(31, 78, 121);
    private static final Color ACCENT = new Color(46, 134, 222);
    private static final Color LIGHT = new Color(244, 247, 251);
    private static final Color BORDER = new Color(210, 220, 232);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter HUMAN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public void export(ExportData data, String format, String userLabel, HttpServletResponse response) {
        String fmt = format == null ? "pdf" : format.toLowerCase();
        if (!List.of("pdf", "csv", "xlsx", "xls").contains(fmt)) {
            throw new IllegalArgumentException("Format d'export non supporté : " + format);
        }
        try {
            byte[] content;
            String filename = safeName(data.getFileNamePrefix()) + "_" + LocalDateTime.now().format(TS) + "." + fmt;
            switch (fmt) {
                case "csv" -> {
                    content = buildCsv(data);
                    response.setContentType("text/csv;charset=UTF-8");
                }
                case "xlsx" -> {
                    content = buildExcel(data, true);
                    response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                }
                case "xls" -> {
                    content = buildExcel(data, false);
                    response.setContentType("application/vnd.ms-excel");
                }
                default -> {
                    content = buildPdf(data, userLabel);
                    response.setContentType("application/pdf");
                }
            }
            response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            response.setContentLength(content.length);
            try (OutputStream out = response.getOutputStream()) {
                out.write(content);
                out.flush();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Erreur lors de la génération de l'export : " + e.getMessage(), e);
        }
    }

    private String safeName(String s) {
        if (s == null || s.isBlank()) return "export";
        return s.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }

    // ===================== CSV =====================
    private byte[] buildCsv(ExportData data) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(bos, StandardCharsets.UTF_8))) {
            pw.write('\uFEFF'); // BOM UTF-8 pour Excel
            if (data.getMeta() != null && !data.getMeta().isEmpty()) {
                for (String[] m : data.getMeta()) {
                    pw.print(csvLine(new String[]{m[0], m[1]}));
                }
                pw.println();
            }
            if (data.getHeaders() != null && !data.getHeaders().isEmpty()) {
                pw.print(csvLine(data.getHeaders().toArray(new String[0])));
            }
            for (List<String> row : data.getRows()) {
                pw.print(csvLine(row.toArray(new String[0])));
            }
            if (!data.getTotals().isEmpty()) {
                pw.println();
                for (String[] t : data.getTotals()) {
                    pw.print(csvLine(new String[]{t[0], t[1]}));
                }
            }
            if (!data.getNotes().isEmpty()) {
                pw.println();
                for (String n : data.getNotes()) {
                    pw.print(csvLine(new String[]{n}));
                }
            }
            pw.flush();
        }
        return bos.toByteArray();
    }

    private String csvLine(String[] values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(';');
            String v = values[i] == null ? "" : values[i];
            if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                sb.append('"').append(v.replace("\"", "\"\"")).append('"');
            } else sb.append(v);
        }
        sb.append("\r\n");
        return sb.toString();
    }

    // ===================== EXCEL =====================
    private byte[] buildExcel(ExportData data, boolean xlsx) throws IOException {
        try (Workbook wb = xlsx ? new XSSFWorkbook() : new HSSFWorkbook();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(truncateSheetName(data.getSheetName()));
            int r = 0;
            CellStyle titleStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 15);
            titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
            titleStyle.setFont(titleFont);

            Row titleRow = sheet.createRow(r++);
            Cell tc = titleRow.createCell(0);
            tc.setCellValue(data.getTitle() == null ? "" : data.getTitle());
            tc.setCellStyle(titleStyle);

            if (data.getSubtitle() != null && !data.getSubtitle().isBlank()) {
                Row sr = sheet.createRow(r++);
                sr.createCell(0).setCellValue(data.getSubtitle());
            }
            r++;

            CellStyle labelStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font bold = wb.createFont();
            bold.setBold(true);
            labelStyle.setFont(bold);

            if (data.getMeta() != null && !data.getMeta().isEmpty()) {
                for (String[] m : data.getMeta()) {
                    Row row = sheet.createRow(r++);
                    Cell c0 = row.createCell(0);
                    c0.setCellValue(m[0]);
                    c0.setCellStyle(labelStyle);
                    row.createCell(1).setCellValue(m[1]);
                }
                r++;
            }

            if (data.getHeaders() != null && !data.getHeaders().isEmpty()) {
                CellStyle headerStyle = wb.createCellStyle();
                org.apache.poi.ss.usermodel.Font hf = wb.createFont();
                hf.setBold(true);
                hf.setColor(IndexedColors.WHITE.getIndex());
                headerStyle.setFont(hf);
                headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
                headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                headerStyle.setAlignment(HorizontalAlignment.LEFT);
                headerStyle.setWrapText(true);
                headerStyle.setBorderBottom(BorderStyle.THIN);
                headerStyle.setBorderTop(BorderStyle.THIN);
                headerStyle.setBorderLeft(BorderStyle.THIN);
                headerStyle.setBorderRight(BorderStyle.THIN);

                Row hrow = sheet.createRow(r++);
                for (int c = 0; c < data.getHeaders().size(); c++) {
                    Cell cell = hrow.createCell(c);
                    cell.setCellValue(data.getHeaders().get(c));
                    cell.setCellStyle(headerStyle);
                }
                CellStyle rowStyle = wb.createCellStyle();
                rowStyle.setWrapText(true);
                rowStyle.setBorderBottom(BorderStyle.HAIR);
                rowStyle.setBorderTop(BorderStyle.HAIR);
                rowStyle.setBorderLeft(BorderStyle.HAIR);
                rowStyle.setBorderRight(BorderStyle.HAIR);
                int[] widths = new int[data.getHeaders().size()];
                for (int c = 0; c < widths.length; c++) widths[c] = Math.max(12, data.getHeaders().get(c).length() + 4);
                for (List<String> line : data.getRows()) {
                    Row row = sheet.createRow(r++);
                    for (int c = 0; c < line.size(); c++) {
                        Cell cell = row.createCell(c);
                        cell.setCellValue(line.get(c) == null ? "" : line.get(c));
                        cell.setCellStyle(rowStyle);
                        if (c < widths.length) widths[c] = Math.max(widths[c], Math.min(60, (line.get(c) == null ? 0 : line.get(c).length()) + 4));
                    }
                }
                for (int c = 0; c < widths.length; c++) sheet.setColumnWidth(c, Math.min(15000, widths[c] * 256));
                sheet.createFreezePane(0, r - data.getRows().size());
            }

            if (!data.getTotals().isEmpty()) {
                r++;
                for (String[] t : data.getTotals()) {
                    Row row = sheet.createRow(r++);
                    Cell c0 = row.createCell(Math.max(0, data.getHeaders().size() - 2));
                    c0.setCellValue(t[0]);
                    c0.setCellStyle(labelStyle);
                    row.createCell(Math.max(1, data.getHeaders().size() - 1)).setCellValue(t[1]);
                }
            }
            if (!data.getNotes().isEmpty()) {
                r++;
                for (String n : data.getNotes()) {
                    Row row = sheet.createRow(r++);
                    Cell c = row.createCell(0);
                    c.setCellValue(n);
                    if (data.getHeaders() != null && data.getHeaders().size() > 1) {
                        sheet.addMergedRegion(new CellRangeAddress(r - 1, r - 1, 0, Math.min(5, data.getHeaders().size() - 1)));
                    }
                }
            }
            wb.write(bos);
            return bos.toByteArray();
        }
    }

    private String truncateSheetName(String n) {
        if (n == null || n.isBlank()) return "Données";
        String clean = n.replaceAll("[\\\\/?*\\[\\]:]", " ");
        return clean.length() > 31 ? clean.substring(0, 31) : clean;
    }

    // ===================== PDF =====================
    private byte[] buildPdf(ExportData data, String userLabel) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        boolean landscape = data.isLandscape();
        Document doc = new Document(landscape ? PageSize.A4.rotate() : PageSize.A4, 28, 28, 30, 42);
        PdfWriter writer;
        try {
            writer = PdfWriter.getInstance(doc, bos);
        } catch (DocumentException e) {
            throw new IOException(e);
        }
        String footerTexte = "SOA Technologies SARL – Achat & Stock";
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter w, Document d) {
                PdfContentByte cb = w.getDirectContent();
                try {
                    cb.setColorStroke(BORDER);
                    cb.setLineWidth(0.5f);
                    cb.moveTo(d.left(), d.bottom() - 16);
                    cb.lineTo(d.right(), d.bottom() - 16);
                    cb.stroke();
                    Font f = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Color.GRAY);
                    ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(footerTexte, f), d.left(), d.bottom() - 28, 0);
                    ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                            new Phrase("Page " + w.getPageNumber(), f), d.right(), d.bottom() - 28, 0);
                } catch (Exception ignored) { }
            }
        });
        doc.open();
        try {
            addPdfHeader(doc, data, userLabel);
            if (data.getMeta() != null && !data.getMeta().isEmpty()) addPdfMeta(doc, data.getMeta());
            if (data.getHeaders() != null && !data.getHeaders().isEmpty()) addPdfTable(doc, data, landscape);
            if (!data.getTotals().isEmpty()) addPdfTotals(doc, data.getTotals());
            if (!data.getNotes().isEmpty()) {
                doc.add(new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 6)));
                for (String n : data.getNotes()) {
                    Paragraph p = new Paragraph(n, FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, MUTED));
                    p.setSpacingAfter(2);
                    doc.add(p);
                }
            }
        } catch (DocumentException e) {
            throw new IOException(e);
        } finally {
            doc.close();
        }
        return bos.toByteArray();
    }

    private void addPdfHeader(Document doc, ExportData data, String userLabel) throws DocumentException {
        PdfPTable header = new PdfPTable(new float[]{34, 66});
        header.setWidthPercentage(100);
        header.setSpacingAfter(12);

        PdfPCell brand = new PdfPCell();
        brand.setBackgroundColor(PRIMARY);
        brand.setBorderColor(PRIMARY);
        brand.setPadding(10);
        Paragraph pLogo = new Paragraph("SOA", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Color.WHITE));
        pLogo.setLeading(21);
        brand.addElement(pLogo);
        Paragraph pSub = new Paragraph("TECHNOLOGIES SARL\nAchats & Stock", FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new Color(220, 232, 245)));
        pSub.setLeading(11);
        brand.addElement(pSub);
        header.addCell(brand);

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setPadding(4);
        Paragraph pTitle = new Paragraph(data.getTitle() == null ? "Export" : data.getTitle(),
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, PRIMARY));
        pTitle.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(pTitle);
        if (data.getSubtitle() != null && !data.getSubtitle().isBlank()) {
            Paragraph pSub2 = new Paragraph(data.getSubtitle(), FontFactory.getFont(FontFactory.HELVETICA, 9.5f, MUTED));
            pSub2.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(pSub2);
        }
        Paragraph pGen = new Paragraph("Édité le " + LocalDateTime.now().format(HUMAN)
                + (userLabel == null || userLabel.isBlank() ? "" : " par " + userLabel),
                FontFactory.getFont(FontFactory.HELVETICA, 8, MUTED));
        pGen.setAlignment(Element.ALIGN_RIGHT);
        pGen.setSpacingBefore(4);
        right.addElement(pGen);
        header.addCell(right);
        doc.add(header);
    }

    private void addPdfMeta(Document doc, List<String[]> meta) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{26, 74});
        table.setWidthPercentage(100);
        table.setSpacingAfter(10);
        Font lf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, MUTED);
        Font vf = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
        for (String[] m : meta) {
            PdfPCell lc = new PdfPCell(new Phrase(m[0], lf));
            lc.setBackgroundColor(LIGHT);
            lc.setBorderColor(BORDER);
            lc.setPadding(5);
            PdfPCell vc = new PdfPCell(new Phrase(m[1] == null ? "-" : m[1], vf));
            vc.setBorderColor(BORDER);
            vc.setPadding(5);
            table.addCell(lc);
            table.addCell(vc);
        }
        doc.add(table);
    }

    private void addPdfTable(Document doc, ExportData data, boolean landscape) throws DocumentException {
        // Largeur auto : première colonne plus large pour les libellés, petites pour les nombres
        int n = data.getHeaders().size();
        float[] widths = new float[n];
        for (int i = 0; i < n; i++) {
            String h = data.getHeaders().get(i).toLowerCase();
            if (h.contains("motif") || h.contains("justification") || h.contains("détails") || h.contains("libellé")) widths[i] = 3.2f;
            else if (h.contains("article") || h.contains("fournisseur") || h.contains("désignation")) widths[i] = 2.4f;
            else widths[i] = 1.25f;
        }
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        Font hf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
        Font cf = FontFactory.getFont(FontFactory.HELVETICA, 7.6f, Color.BLACK);
        for (String h : data.getHeaders()) {
            PdfPCell cell = new PdfPCell(new Phrase(h, hf));
            cell.setBackgroundColor(PRIMARY);
            cell.setBorderColor(PRIMARY);
            cell.setPadding(5);
            cell.setHorizontalAlignment(Element.ALIGN_LEFT);
            table.addCell(cell);
        }
        boolean alt = false;
        for (List<String> row : data.getRows()) {
            for (int c = 0; c < n; c++) {
                String val = c < row.size() && row.get(c) != null ? row.get(c) : "";
                PdfPCell cell = new PdfPCell(new Phrase(val, cf));
                cell.setBorderColor(BORDER);
                cell.setPadding(4);
                cell.setBackgroundColor(alt ? LIGHT : Color.WHITE);
                table.addCell(cell);
            }
            alt = !alt;
            if (table.getRows().size() > 600) {
                doc.add(table);
                table = new PdfPTable(widths);
                table.setWidthPercentage(100);
                table.setHeaderRows(1);
                for (String h : data.getHeaders()) {
                    PdfPCell cell = new PdfPCell(new Phrase(h, hf));
                    cell.setBackgroundColor(PRIMARY);
                    cell.setBorderColor(PRIMARY);
                    cell.setPadding(5);
                    table.addCell(cell);
                }
            }
        }
        if (data.getRows().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Aucune donnée à afficher.", cf));
            empty.setColspan(n);
            empty.setPadding(8);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        }
        doc.add(table);
    }

    private void addPdfTotals(Document doc, List<String[]> totals) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{70, 30});
        table.setWidthPercentage(48);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.setSpacingBefore(8);
        Font lf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
        Font vf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, PRIMARY);
        for (String[] t : totals) {
            PdfPCell lc = new PdfPCell(new Phrase(t[0], lf));
            lc.setBorderColor(BORDER);
            lc.setPadding(5);
            lc.setHorizontalAlignment(Element.ALIGN_RIGHT);
            lc.setBackgroundColor(LIGHT);
            PdfPCell vc = new PdfPCell(new Phrase(t[1], vf));
            vc.setBorderColor(BORDER);
            vc.setPadding(5);
            vc.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(lc);
            table.addCell(vc);
        }
        doc.add(table);
    }
}
