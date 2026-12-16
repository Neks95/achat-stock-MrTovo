package com.tovo.stock.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Modèle générique d'export (liste de données ou document métier).
 */
@Getter
@Setter
public class ExportData {
    private String title;
    private String subtitle;
    private String fileNamePrefix = "export";
    private String sheetName = "Données";
    private List<String[]> meta = new ArrayList<>();
    private List<String> headers = new ArrayList<>();
    private List<List<String>> rows = new ArrayList<>();
    private List<String[]> totals = new ArrayList<>();
    private List<String> notes = new ArrayList<>();
    private boolean landscape = false;

    public ExportData addMeta(String label, String value) {
        meta.add(new String[]{label, value == null ? "-" : value});
        return this;
    }

    public ExportData addTotal(String label, String value) {
        totals.add(new String[]{label, value == null ? "-" : value});
        return this;
    }

    public ExportData addNote(String note) {
        notes.add(note);
        return this;
    }

    public ExportData row(Object... values) {
        List<String> r = new ArrayList<>();
        for (Object v : values) r.add(v == null ? "" : String.valueOf(v));
        rows.add(r);
        return this;
    }
}
