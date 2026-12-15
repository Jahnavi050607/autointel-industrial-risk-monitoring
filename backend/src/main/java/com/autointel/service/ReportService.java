package com.autointel.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Service;

import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.QualityInspectionEntity;
import com.autointel.model.WorkforceShiftEntity;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

@Service
public class ReportService {

    private final DataLoaderService dataLoader;
    private final DataProcessorService processor;

    public ReportService(DataLoaderService dataLoader, DataProcessorService processor) {
        this.dataLoader = dataLoader;
        this.processor = processor;
    }

    public List<Map<String, Object>> historicalDisruptions() {
        List<ProductionLogEntity> prod = dataLoader.getData().getProductionLogs();
        if (prod.isEmpty()) return List.of();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ProductionLogEntity p : prod) {
            if (p.getPlannedUnits() == null || p.getPlannedUnits() == 0 || p.getActualUnits() == null) continue;
            double rate = (double) p.getActualUnits() / p.getPlannedUnits();
            String rem = p.getRemarks() != null ? p.getRemarks() : "";
            if (rate < 0.85 || "Machine interruption".equals(rem) || "Material shortage".equals(rem)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", p.getDate() != null ? p.getDate().toString() : null);
                m.put("production_id", p.getProductionId());
                m.put("production_line", p.getProductionLine());
                m.put("department", p.getDepartment());
                m.put("shift", p.getShift());
                m.put("planned_units", p.getPlannedUnits());
                m.put("actual_units", p.getActualUnits());
                m.put("achievement_rate", round3(rate));
                m.put("remarks", p.getRemarks());
                rows.add(m);
            }
        }
        rows.sort((a, b) -> String.valueOf(b.get("date")).compareTo(String.valueOf(a.get("date"))));
        return rows;
    }

    public List<Map<String, Object>> productionPerformance() {
        List<ProductionLogEntity> prod = dataLoader.getData().getProductionLogs();
        if (prod.isEmpty()) return List.of();
        Map<LocalDate, long[]> byWeek = new TreeMap<>();
        for (ProductionLogEntity p : prod) {
            if (p.getDate() == null) continue;
            LocalDate weekStart = p.getDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            long[] agg = byWeek.computeIfAbsent(weekStart, k -> new long[2]);
            agg[0] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            agg[1] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (var e : byWeek.entrySet()) {
            long pl = e.getValue()[0], ac = e.getValue()[1];
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("week", e.getKey().toString());
            m.put("planned", pl);
            m.put("actual", ac);
            m.put("achievement_rate", pl > 0 ? round3((double) ac / pl) : 0.0);
            out.add(m);
        }
        return out;
    }

    public List<Map<String, Object>> departmentPerformance() {
        FactoryData data = dataLoader.getData();
        List<ProductionLogEntity> prod = data.getProductionLogs();
        if (prod.isEmpty()) return List.of();

        Map<String, long[]> byDept = new TreeMap<>();
        Map<String, String> lineDept = processor.lineToDepartment(data);
        for (ProductionLogEntity p : prod) {
            if (p.getDepartment() == null) continue;
            long[] agg = byDept.computeIfAbsent(p.getDepartment(), k -> new long[3]);
            agg[0]++;
            agg[1] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            agg[2] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }

        Map<String, long[]> qByDept = new HashMap<>();
        for (QualityInspectionEntity q : data.getQualityInspection()) {
            String dept = lineDept.get(q.getProductionLine());
            if (dept == null) continue;
            long[] qa = qByDept.computeIfAbsent(dept, k -> new long[2]);
            qa[0] += q.getInspectedUnits() != null ? q.getInspectedUnits() : 0;
            qa[1] += q.getDefectiveUnits() != null ? q.getDefectiveUnits() : 0;
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (var e : byDept.entrySet()) {
            long[] a = e.getValue();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("department", e.getKey());
            m.put("runs", a[0]);
            m.put("planned", a[1]);
            m.put("actual", a[2]);
            m.put("achievement_rate", a[1] > 0 ? round3((double) a[2] / a[1]) : 0.0);
            long[] qa = qByDept.get(e.getKey());
            if (qa != null) {
                m.put("inspected", qa[0]);
                m.put("defective", qa[1]);
                m.put("defect_rate", qa[0] > 0 ? round4((double) qa[1] / qa[0]) : 0.0);
            }
            out.add(m);
        }
        return out;
    }

    public List<Map<String, Object>> downtimeHistory() {
        List<MaintenanceRecordEntity> m = dataLoader.getData().getMaintenanceRecords();
        if (m.isEmpty()) return List.of();
        Map<LocalDate, double[]> byMonth = new TreeMap<>();
        for (MaintenanceRecordEntity r : m) {
            if (!"completed".equalsIgnoreCase(r.getMaintenanceStatus()) || r.getMaintenanceDate() == null) continue;
            LocalDate month = r.getMaintenanceDate().withDayOfMonth(1);
            double[] agg = byMonth.computeIfAbsent(month, k -> new double[2]);
            agg[0] += 1;
            agg[1] += r.getDowntimeHours() != null ? r.getDowntimeHours() : 0.0;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (var e : byMonth.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", e.getKey().toString());
            row.put("events", (long) e.getValue()[0]);
            row.put("downtime_hours", Math.round(e.getValue()[1] * 100.0) / 100.0);
            out.add(row);
        }
        return out;
    }

    public List<Map<String, Object>> riskTrends() {
        FactoryData data = dataLoader.getData();
        Map<LocalDate, Map<String, Object>> byDate = new TreeMap<>();

        Map<LocalDate, int[]> prodAgg = new HashMap<>();
        for (ProductionLogEntity p : data.getProductionLogs()) {
            if (p.getDate() == null) continue;
            int[] a = prodAgg.computeIfAbsent(p.getDate(), k -> new int[2]);
            a[0]++;
            if (p.getPlannedUnits() != null && p.getPlannedUnits() > 0 && p.getActualUnits() != null) {
                if ((double) p.getActualUnits() / p.getPlannedUnits() < 0.85) a[1]++;
            }
        }
        for (var e : prodAgg.entrySet()) {
            Map<String, Object> m = byDate.computeIfAbsent(e.getKey(), d -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("date", d.toString());
                return row;
            });
            m.put("runs", e.getValue()[0]);
            m.put("shortfall_runs", e.getValue()[1]);
        }

        Map<LocalDate, long[]> qAgg = new HashMap<>();
        for (QualityInspectionEntity q : data.getQualityInspection()) {
            if (q.getDate() == null) continue;
            long[] a = qAgg.computeIfAbsent(q.getDate(), k -> new long[2]);
            a[0] += q.getInspectedUnits() != null ? q.getInspectedUnits() : 0;
            a[1] += q.getDefectiveUnits() != null ? q.getDefectiveUnits() : 0;
        }
        for (var e : qAgg.entrySet()) {
            Map<String, Object> m = byDate.computeIfAbsent(e.getKey(), d -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("date", d.toString());
                return row;
            });
            m.put("defect_rate", e.getValue()[0] > 0 ? round4((double) e.getValue()[1] / e.getValue()[0]) : 0.0);
        }

        Map<LocalDate, long[]> wAgg = new HashMap<>();
        for (WorkforceShiftEntity w : data.getWorkforceShifts()) {
            if (w.getDate() == null) continue;
            long[] a = wAgg.computeIfAbsent(w.getDate(), k -> new long[2]);
            a[0] += w.getRequiredWorkers() != null ? w.getRequiredWorkers() : 0;
            a[1] += w.getAbsentWorkers() != null ? w.getAbsentWorkers() : 0;
        }
        for (var e : wAgg.entrySet()) {
            Map<String, Object> m = byDate.computeIfAbsent(e.getKey(), d -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("date", d.toString());
                return row;
            });
            m.put("absence_rate", e.getValue()[0] > 0 ? round4((double) e.getValue()[1] / e.getValue()[0]) : 0.0);
        }

        return new ArrayList<>(byDate.values());
    }

    public List<Map<String, Object>> alertsFrame(List<Map<String, Object>> alerts, boolean resolvedOnly) {
        List<String> cols = List.of("id", "title", "category", "severity", "risk_score", "department",
                "status", "assigned_department", "escalated", "created_at", "resolved_at");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> a : alerts) {
            if (resolvedOnly && !"Resolved".equals(a.get("status"))) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            for (String c : cols) row.put(c, a.get(c));
            out.add(row);
        }
        return out;
    }

    public byte[] toCsvBytes(List<Map<String, Object>> rows) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // UTF-8 BOM
        out.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        if (rows.isEmpty()) {
            return out.toByteArray();
        }
        List<String> headers = new ArrayList<>(rows.get(0).keySet());
        try (OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(headers.toArray(String[]::new)).build())) {
            for (Map<String, Object> r : rows) {
                List<Object> vals = new ArrayList<>(headers.size());
                for (String h : headers) {
                    Object v = r.get(h);
                    vals.add(v != null ? String.valueOf(v) : "");
                }
                printer.printRecord(vals);
            }
        }
        return out.toByteArray();
    }

    public byte[] toPdfBytes(String title, List<Map.Entry<String, List<Map<String, Object>>>> sections, List<String> notes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font h2Font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
        Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 9);
        Font italicFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8);
        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7, java.awt.Color.WHITE);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 7);

        doc.add(new Paragraph("AUTOINTEL - " + title, titleFont));
        doc.add(new Paragraph("Generated " + DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(LocalDateTime.now()), normalFont));
        for (String n : notes) {
            doc.add(new Paragraph(n, italicFont));
        }

        for (var sec : sections) {
            Paragraph sp = new Paragraph(sec.getKey(), h2Font);
            sp.setSpacingBefore(12);
            sp.setSpacingAfter(4);
            doc.add(sp);

            List<Map<String, Object>> rows = sec.getValue();
            if (rows == null || rows.isEmpty()) {
                doc.add(new Paragraph("No data.", normalFont));
                continue;
            }
            List<String> cols = new ArrayList<>(rows.get(0).keySet());
            PdfPTable table = new PdfPTable(cols.size());
            table.setWidthPercentage(100);
            table.setHeaderRows(1);

            for (String c : cols) {
                PdfPCell cell = new PdfPCell(new Phrase(c, headerFont));
                cell.setBackgroundColor(new java.awt.Color(15, 23, 42));
                cell.setPadding(4);
                table.addCell(cell);
            }

            int limit = Math.min(60, rows.size());
            for (int i = 0; i < limit; i++) {
                Map<String, Object> row = rows.get(i);
                java.awt.Color bg = (i % 2 == 1) ? new java.awt.Color(245, 249, 252) : java.awt.Color.WHITE;
                for (String c : cols) {
                    Object val = row.get(c);
                    String txt = val == null ? "" : String.valueOf(val);
                    if (txt.length() > 40) txt = txt.substring(0, 40);
                    PdfPCell cell = new PdfPCell(new Phrase(txt, cellFont));
                    cell.setBackgroundColor(bg);
                    cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                    cell.setPadding(3);
                    table.addCell(cell);
                }
            }
            doc.add(table);
            if (rows.size() > 60) {
                doc.add(new Paragraph("Showing 60 of " + rows.size() + " rows. Download the CSV for all rows.", italicFont));
            }
        }
        doc.close();
        return out.toByteArray();
    }

    private double round3(double v) { return Math.round(v * 1000.0) / 1000.0; }
    private double round4(double v) { return Math.round(v * 10000.0) / 10000.0; }
}
