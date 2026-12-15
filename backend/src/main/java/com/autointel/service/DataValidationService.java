package com.autointel.service;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

@Service
public class DataValidationService {

    private static final Pattern CAMEL_PATTERN = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Pattern NON_ALNUM_PATTERN = Pattern.compile("[^0-9a-zA-Z]+");
    private static final Set<String> NA_VALUES = Set.of("", "NA", "N/A", "null", "NULL", "-");

    private static final List<DateFormatSpec> DATE_FORMATS = List.of(
            new DateFormatSpec("%Y-%m-%d", DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)),
            new DateFormatSpec("%d-%b-%Y", new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d-MMM-yyyy").toFormatter(Locale.ENGLISH)),
            new DateFormatSpec("%d/%m/%Y", DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ENGLISH)),
            new DateFormatSpec("%m/%d/%Y", DateTimeFormatter.ofPattern("M/d/yyyy", Locale.ENGLISH)),
            new DateFormatSpec("%d-%m-%Y", DateTimeFormatter.ofPattern("d-M-yyyy", Locale.ENGLISH)),
            new DateFormatSpec("%Y/%m/%d", DateTimeFormatter.ofPattern("yyyy/M/d", Locale.ENGLISH)),
            new DateFormatSpec("%d %b %Y", new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.ENGLISH))
    );

    public record DateFormatSpec(String pyFormat, DateTimeFormatter formatter) {}

    public record DatasetSchema(
            String key,
            String label,
            String filename,
            String idColumn,
            Map<String, String> required,
            Map<String, String> optional,
            Set<String> nullable
    ) {}

    public record ParsedCsv(List<String> columns, List<Map<String, String>> rows) {}

    public record DetectionResult(String key, double score) {}

    public static final Map<String, DatasetSchema> SCHEMAS = new LinkedHashMap<>();

    static {
        SCHEMAS.put("production_logs", new DatasetSchema(
                "production_logs", "Production Logs", "Production_Logs.csv", "production_id",
                orderedMap("production_id", "id", "date", "date", "production_line", "text", "planned_units", "int", "actual_units", "int", "shift", "category"),
                orderedMap("department", "category", "vehicle_model", "category", "production_gap", "int", "achievement_rate", "float", "supervisor", "text", "remarks", "category"),
                Set.of()
        ));
        SCHEMAS.put("machine_status", new DatasetSchema(
                "machine_status", "Machine Status", "Machine_Status.csv", "machine_id",
                orderedMap("machine_id", "id", "production_line", "text", "temperature", "float", "vibration", "float", "operating_hours", "float", "machine_status", "category", "last_maintenance_date", "date"),
                orderedMap("department", "category", "machine_type", "text", "maintenance_interval_days", "int"),
                Set.of()
        ));
        SCHEMAS.put("maintenance_records", new DatasetSchema(
                "maintenance_records", "Maintenance Records", "Maintenance_Records.csv", "maintenance_id",
                orderedMap("maintenance_id", "id", "machine_id", "text", "maintenance_date", "date", "maintenance_type", "category", "downtime_hours", "float", "maintenance_status", "category"),
                Map.of(),
                Set.of()
        ));
        SCHEMAS.put("material_supplier", new DatasetSchema(
                "material_supplier", "Material & Supplier", "Material_Supplier.csv", null,
                orderedMap("material_id", "text", "supplier_id", "text", "material_name", "text", "expected_delivery_date", "date", "actual_delivery_date", "date", "supplier_status", "category"),
                orderedMap("delivery_id", "id", "department", "category"),
                Set.of("actual_delivery_date")
        ));
        SCHEMAS.put("inventory", new DatasetSchema(
                "inventory", "Inventory", "Inventory.csv", "inventory_id",
                orderedMap("inventory_id", "id", "material_id", "text", "available_quantity", "float", "minimum_stock_level", "float", "reserved_quantity", "float"),
                orderedMap("material_name", "text", "department", "category"),
                Set.of()
        ));
        SCHEMAS.put("quality_inspection", new DatasetSchema(
                "quality_inspection", "Quality Inspection", "Quality_Inspection.csv", "inspection_id",
                orderedMap("inspection_id", "id", "production_line", "text", "date", "date", "inspected_units", "int", "defective_units", "int", "defect_type", "category"),
                orderedMap("production_id", "text"),
                Set.of()
        ));
        SCHEMAS.put("workforce_shifts", new DatasetSchema(
                "workforce_shifts", "Workforce Shifts", "Workforce_Shifts.csv", "workforce_id",
                orderedMap("workforce_id", "id", "department", "category", "shift", "category", "required_workers", "int", "available_workers", "int", "absent_workers", "int"),
                orderedMap("date", "date"),
                Set.of()
        ));
        SCHEMAS.put("production_orders", new DatasetSchema(
                "production_orders", "Production Orders", "Production_Orders.csv", "order_id",
                orderedMap("order_id", "id", "customer", "text", "product", "text", "quantity", "int", "priority", "category", "planned_start_date", "date", "planned_delivery_date", "date", "order_status", "category"),
                orderedMap("key_material_id", "text"),
                Set.of()
        ));
    }

    private static Map<String, String> orderedMap(String... kv) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put(kv[i], kv[i + 1]);
        }
        return map;
    }

    public String normalizeColumn(String name) {
        if (name == null) return "";
        String s = name.replace("\uFEFF", "").trim();
        s = CAMEL_PATTERN.matcher(s).replaceAll("$1_$2");
        s = NON_ALNUM_PATTERN.matcher(s).replaceAll("_");
        s = s.replaceAll("^_+|_+$", "");
        return s.toLowerCase(Locale.ROOT);
    }

    public ParsedCsv readCsv(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreHeaderCase(false)
                     .setTrim(false)
                     .build()
                     .parse(reader)) {
            List<String> rawHeaders = parser.getHeaderNames();
            List<String> columns = rawHeaders.stream().map(this::normalizeColumn).toList();
            List<Map<String, String>> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<>();
                for (int i = 0; i < columns.size(); i++) {
                    String val = i < record.size() ? record.get(i) : null;
                    if (val != null) {
                        val = val.trim();
                        if (NA_VALUES.contains(val)) {
                            val = null;
                        }
                    }
                    row.put(columns.get(i), val);
                }
                rows.add(row);
            }
            return new ParsedCsv(columns, rows);
        }
    }

    public DetectionResult detectDataset(List<String> columns, String filename) {
        Set<String> cols = new HashSet<>(columns);
        String stem = "";
        if (filename != null && !filename.isBlank()) {
            int dot = filename.lastIndexOf('.');
            String base = dot > 0 ? filename.substring(0, dot) : filename;
            stem = normalizeColumn(base);
        }
        String best = null;
        double bestScore = 0.0;
        for (var entry : SCHEMAS.entrySet()) {
            String key = entry.getKey();
            DatasetSchema schema = entry.getValue();
            Set<String> req = schema.required().keySet();
            long matches = req.stream().filter(cols::contains).count();
            double score = (double) matches / req.size();
            String schemaStem = normalizeColumn(schema.filename().substring(0, schema.filename().length() - 4));
            if (!stem.isEmpty() && (stem.equals(key) || stem.equals(schemaStem))) {
                score += 0.05;
            }
            if (score > bestScore) {
                best = key;
                bestScore = score;
            }
        }
        if (bestScore >= 0.6) {
            return new DetectionResult(best, Math.round(Math.min(bestScore, 1.0) * 100.0) / 100.0);
        }
        return new DetectionResult(null, Math.round(bestScore * 100.0) / 100.0);
    }

    public DateFormatSpec detectDateFormat(List<String> values) {
        List<String> nonNull = values.stream().filter(v -> v != null && !v.isBlank()).toList();
        if (nonNull.isEmpty()) return null;
        for (DateFormatSpec spec : DATE_FORMATS) {
            long ok = nonNull.stream().filter(v -> tryParseDate(v, spec.formatter()) != null).count();
            if ((double) ok / nonNull.size() >= 0.95) {
                return spec;
            }
        }
        return null;
    }

    public LocalDate parseDate(String val, DateFormatSpec preferred) {
        if (val == null || val.isBlank()) return null;
        if (preferred != null) {
            LocalDate d = tryParseDate(val, preferred.formatter());
            if (d != null) return d;
        }
        for (DateFormatSpec spec : DATE_FORMATS) {
            LocalDate d = tryParseDate(val, spec.formatter());
            if (d != null) return d;
        }
        return null;
    }

    private LocalDate tryParseDate(String val, DateTimeFormatter fmt) {
        try {
            return LocalDate.parse(val.trim(), fmt);
        } catch (Exception e) {
            return null;
        }
    }

    public Map<String, Object> validate(ParsedCsv csv, String key) {
        DatasetSchema schema = SCHEMAS.get(key);
        List<Map<String, Object>> errors = new ArrayList<>();
        List<Map<String, Object>> warnings = new ArrayList<>();
        List<Map<String, Object>> columnReport = new ArrayList<>();

        Set<String> colSet = new LinkedHashSet<>(csv.columns());
        List<String> missingCols = schema.required().keySet().stream()
                .filter(c -> !colSet.contains(c))
                .toList();
        if (!missingCols.isEmpty()) {
            errors.add(Map.of(
                    "type", "missing_columns",
                    "message", "Missing required columns: " + String.join(", ", missingCols),
                    "columns", missingCols
            ));
        }

        Set<String> known = new HashSet<>(schema.required().keySet());
        known.addAll(schema.optional().keySet());
        known.add("data_source");
        List<String> extra = csv.columns().stream().filter(c -> !known.contains(c)).toList();
        if (!extra.isEmpty()) {
            warnings.add(Map.of(
                    "type", "extra_columns",
                    "message", "Extra columns kept but not used: " + String.join(", ", extra)
            ));
        }
        if (csv.rows().isEmpty()) {
            errors.add(Map.of("type", "empty", "message", "The file has no data rows."));
        }

        Map<String, String> allCols = new LinkedHashMap<>(schema.required());
        allCols.putAll(schema.optional());

        int totalMissing = 0;
        for (String c : csv.columns()) {
            for (var r : csv.rows()) {
                if (r.get(c) == null) totalMissing++;
            }
        }

        for (var entry : allCols.entrySet()) {
            String col = entry.getKey();
            String typ = entry.getValue();
            if (!colSet.contains(col)) continue;

            boolean isReq = schema.required().containsKey(col);
            List<String> vals = csv.rows().stream().map(r -> r.get(col)).toList();
            int missing = (int) vals.stream().filter(v -> v == null).count();
            int invalid = 0;
            String dateFmt = null;
            List<String> examples = new ArrayList<>();

            if ("date".equals(typ)) {
                DateFormatSpec spec = detectDateFormat(vals);
                dateFmt = spec != null ? spec.pyFormat() : null;
                for (String v : vals) {
                    if (v != null && parseDate(v, spec) == null) {
                        invalid++;
                        if (examples.size() < 3) examples.add(v);
                    }
                }
            } else if ("int".equals(typ) || "float".equals(typ)) {
                int nonInt = 0;
                int negatives = 0;
                for (String v : vals) {
                    if (v == null) continue;
                    try {
                        double num = Double.parseDouble(v);
                        if (Double.isNaN(num) || Double.isInfinite(num)) {
                            invalid++;
                            if (examples.size() < 3) examples.add(v);
                        } else {
                            if ("int".equals(typ) && num % 1.0 != 0.0) {
                                nonInt++;
                            }
                            if (num < 0 && !"production_gap".equals(col)) {
                                negatives++;
                            }
                        }
                    } catch (NumberFormatException e) {
                        invalid++;
                        if (examples.size() < 3) examples.add(v);
                    }
                }
                if (nonInt > 0) {
                    warnings.add(Map.of("type", "non_integer", "message", col + ": " + nonInt + " values are not whole numbers"));
                }
                if (negatives > 0) {
                    warnings.add(Map.of("type", "negative_values", "message", col + ": " + negatives + " negative values"));
                }
            }

            String level = "ok";
            if (invalid > 0) {
                Map<String, Object> issue = new LinkedHashMap<>();
                issue.put("type", "invalid_values");
                issue.put("message", col + ": " + invalid + " values are not a valid " + typ);
                issue.put("examples", examples);
                (isReq ? errors : warnings).add(issue);
                level = isReq ? "error" : "warning";
            }
            if (missing > 0 && !schema.nullable().contains(col)) {
                warnings.add(Map.of("type", "missing_values", "message", col + ": " + missing + " missing values"));
                if ("ok".equals(level)) level = "warning";
            }

            Map<String, Object> colRep = new LinkedHashMap<>();
            colRep.put("column", col);
            colRep.put("type", typ);
            colRep.put("required", isReq);
            colRep.put("missing", missing);
            colRep.put("invalid", invalid);
            colRep.put("date_format", dateFmt);
            colRep.put("status", level);
            columnReport.add(colRep);
        }

        // Duplicate rows
        Set<List<String>> seenRows = new HashSet<>();
        int dupRows = 0;
        for (var r : csv.rows()) {
            List<String> tuple = csv.columns().stream().map(r::get).toList();
            if (!seenRows.add(tuple)) dupRows++;
        }
        if (dupRows > 0) {
            warnings.add(Map.of("type", "duplicate_rows", "message", dupRows + " fully duplicated rows"));
        }

        // Duplicate IDs
        int dupIds = 0;
        if (schema.idColumn() != null && colSet.contains(schema.idColumn())) {
            Set<String> seenIds = new HashSet<>();
            for (var r : csv.rows()) {
                String idVal = r.get(schema.idColumn());
                if (idVal != null && !seenIds.add(idVal)) dupIds++;
            }
            if (dupIds > 0) {
                errors.add(Map.of("type", "duplicate_ids", "message", schema.idColumn() + ": " + dupIds + " duplicated IDs"));
            }
        }

        boolean synthetic = colSet.contains("data_source") && csv.rows().stream()
                .anyMatch(r -> "synthetic".equalsIgnoreCase(r.get("data_source")));

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("dataset", key);
        report.put("label", schema.label());
        report.put("rows", csv.rows().size());
        report.put("columns", csv.columns());
        report.put("missing_columns", missingCols);
        report.put("extra_columns", extra);
        report.put("duplicate_rows", dupRows);
        report.put("duplicate_ids", dupIds);
        report.put("missing_values", totalMissing);
        report.put("column_report", columnReport);
        report.put("errors", errors);
        report.put("warnings", warnings);
        report.put("valid", errors.isEmpty());
        report.put("synthetic", synthetic);
        return report;
    }

    public List<Map<String, Object>> preview(ParsedCsv csv, int n) {
        int limit = Math.min(n, csv.rows().size());
        List<Map<String, Object>> out = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            out.add(new LinkedHashMap<>(csv.rows().get(i)));
        }
        return out;
    }
}
