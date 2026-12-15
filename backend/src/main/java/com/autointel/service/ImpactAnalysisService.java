package com.autointel.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.ProductionOrderEntity;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@Service
public class ImpactAnalysisService {

    public static final Map<String, Object> DEFAULT_ASSUMPTIONS = new LinkedHashMap<>() {{
        put("currency", "INR");
        put("shift_hours", 8.0);
        put("margin_per_vehicle", 60000.0);
        put("downtime_cost_per_hour", 150000.0);
        put("rework_cost_per_unit", 8000.0);
        put("late_penalty_per_unit_day", 500.0);
        put("default_supplier_delay_days", 3.0);
    }};

    public static final Map<String, String> ASSUMPTION_LABELS = new LinkedHashMap<>() {{
        put("shift_hours", "Hours per production run (shift)");
        put("margin_per_vehicle", "Contribution margin lost per vehicle not built");
        put("downtime_cost_per_hour", "Cost of one hour of line downtime");
        put("rework_cost_per_unit", "Rework / scrap cost per defective unit");
        put("late_penalty_per_unit_day", "Late-delivery cost per vehicle per day");
        put("default_supplier_delay_days", "Supplier delay used when no history exists");
    }};

    private final DataLoaderService dataLoader;

    public ImpactAnalysisService(DataLoaderService dataLoader) {
        this.dataLoader = dataLoader;
    }

    private Map<String, Object> v(Double value, String kind, String unit, String note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("value", value != null && !value.isNaN() && !value.isInfinite() ? Math.round(value * 100.0) / 100.0 : null);
        m.put("kind", kind);
        m.put("unit", unit);
        m.put("note", note);
        return m;
    }

    private double asDouble(Map<String, Object> m, String key, double fallback) {
        Object o = m.get(key);
        return o instanceof Number n ? n.doubleValue() : fallback;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> riskImpact(Map<String, Object> risk, AnalysisResult analysis, Map<String, Object> assumptions) {
        FactoryData data = dataLoader.getData();
        List<ProductionLogEntity> prod = data.getProductionLogs();
        List<MaintenanceRecordEntity> maint = data.getMaintenanceRecords();

        double shiftHours = asDouble(assumptions, "shift_hours", 8.0);
        double marginPerVehicle = asDouble(assumptions, "margin_per_vehicle", 60000.0);
        double downtimeCostPerHour = asDouble(assumptions, "downtime_cost_per_hour", 150000.0);
        double reworkCostPerUnit = asDouble(assumptions, "rework_cost_per_unit", 8000.0);
        double latePenaltyPerUnitDay = asDouble(assumptions, "late_penalty_per_unit_day", 500.0);
        double defaultDelayDays = asDouble(assumptions, "default_supplier_delay_days", 3.0);
        String currency = String.valueOf(assumptions.getOrDefault("currency", "INR"));

        Map<String, Double> uphLine = new HashMap<>();
        double uphAll = 0.0;
        if (!prod.isEmpty()) {
            Map<String, List<Integer>> byLine = new HashMap<>();
            long totalUnits = 0;
            for (ProductionLogEntity p : prod) {
                if (p.getActualUnits() != null) {
                    totalUnits += p.getActualUnits();
                    if (p.getProductionLine() != null) {
                        byLine.computeIfAbsent(p.getProductionLine(), k -> new ArrayList<>()).add(p.getActualUnits());
                    }
                }
            }
            uphAll = ((double) totalUnits / prod.size()) / shiftHours;
            for (var e : byLine.entrySet()) {
                double mean = e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0.0);
                uphLine.put(e.getKey(), mean / shiftHours);
            }
        }

        Map<String, Object> ev = (Map<String, Object>) risk.get("evidence");
        String cat = String.valueOf(risk.get("category"));
        List<String> affected = (List<String>) risk.get("affected");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("units_affected", null);
        out.put("downtime_hours", null);
        out.put("orders_at_risk", null);
        out.put("delivery_delay_days", null);
        out.put("capacity_affected_pct", null);
        out.put("financial_impact", null);

        switch (cat) {
            case "machine" -> {
                String mid = affected.isEmpty() ? "" : affected.get(0);
                String line = String.valueOf(ev.get("production_line"));
                List<Double> hist = maint.stream()
                        .filter(m -> mid.equals(m.getMachineId())
                                && "corrective".equalsIgnoreCase(m.getMaintenanceType())
                                && m.getDowntimeHours() != null && m.getDowntimeHours() > 0)
                        .map(MaintenanceRecordEntity::getDowntimeHours)
                        .toList();
                Map<String, Object> dt;
                if (!hist.isEmpty()) {
                    double mean = hist.stream().mapToDouble(Double::doubleValue).average().orElse(4.0);
                    dt = v(mean, "measured", "hours", "Average of " + hist.size() + " past corrective repairs on this machine");
                } else {
                    List<Double> allCorr = maint.stream()
                            .filter(m -> "corrective".equalsIgnoreCase(m.getMaintenanceType()) && m.getDowntimeHours() != null)
                            .map(MaintenanceRecordEntity::getDowntimeHours)
                            .toList();
                    if (!allCorr.isEmpty()) {
                        double mean = allCorr.stream().mapToDouble(Double::doubleValue).average().orElse(4.0);
                        dt = v(mean, "estimate", "hours", "Plant-wide average corrective repair time");
                    } else {
                        dt = v(4.0, "assumption", "hours", "No repair history: 4 hours assumed");
                    }
                }
                double dtVal = ((Number) dt.get("value")).doubleValue();
                double uph = uphLine.getOrDefault(line, uphAll);
                double units = dtVal * uph;
                long linesCount = prod.stream().map(ProductionLogEntity::getProductionLine).distinct().count();
                if (linesCount < 1) linesCount = 1;
                double cost = dtVal * downtimeCostPerHour + units * marginPerVehicle;

                out.put("downtime_hours", dt);
                out.put("units_affected", v(units, "estimate", "vehicles",
                        String.format(Locale.US, "Downtime x %.1f vehicles/hour on %s", uph, line)));
                out.put("capacity_affected_pct", v(100.0 / linesCount, "estimate", "%",
                        "One of " + linesCount + " lines stopped while the repair lasts"));
                out.put("financial_impact", v(cost, "estimate", currency, "Downtime cost + lost margin (assumptions)"));
            }
            case "material" -> {
                List<String> mats = affected.stream().filter(x -> x.startsWith("MAT")).toList();
                List<ProductionOrderEntity> dep = data.getProductionOrders().stream()
                        .filter(o -> o.getKeyMaterialId() != null && mats.contains(o.getKeyMaterialId())
                                && !"completed".equalsIgnoreCase(o.getOrderStatus()))
                        .toList();
                int qtySum = dep.stream().mapToInt(o -> o.getQuantity() != null ? o.getQuantity() : 0).sum();
                double avgLate = ev.get("avg_late_days") instanceof Number n ? n.doubleValue() : 0.0;
                double delay = avgLate > 0 ? avgLate : defaultDelayDays;
                out.put("orders_at_risk", v((double) dep.size(), "measured", "orders", "Open orders that use this material"));
                out.put("units_affected", v((double) qtySum, "measured", "vehicles", "Vehicles in those orders"));
                out.put("delivery_delay_days", v(delay, avgLate > 0 ? "measured" : "assumption", "days",
                        avgLate > 0 ? "Supplier's average past delay" : "No delay history: setting used"));
                out.put("financial_impact", v(qtySum * delay * latePenaltyPerUnitDay, "estimate", currency,
                        "Vehicles x delay days x late-delivery cost"));
            }
            case "quality" -> {
                double d = ev.get("defective_units") instanceof Number n ? n.doubleValue() : 0.0;
                double insp = ev.get("inspected_units") instanceof Number n ? n.doubleValue() : 0.0;
                double rate = ev.get("defect_rate") instanceof Number n ? n.doubleValue() : 0.0;
                double excess = Math.max(d - 0.03 * insp, 0.0);
                out.put("units_affected", v(d, "measured", "vehicles", "Defective units in the last " + ev.get("window_days") + " days"));
                out.put("financial_impact", v(d * reworkCostPerUnit, "estimate", currency, "Defective units x rework cost"));
                out.put("capacity_affected_pct", v(rate * 100.0, "measured", "%",
                        String.format(Locale.US, "%.0f units above the 3%% threshold", excess)));
            }
            case "workforce" -> {
                double avail = ev.get("availability") instanceof Number n ? n.doubleValue() : 1.0;
                double shortShare = 1.0 - avail;
                String dept = (String) risk.get("department");
                double dailyAvg = 0.0;
                if (dept != null && !prod.isEmpty()) {
                    Map<LocalDate, Integer> byDate = new HashMap<>();
                    for (ProductionLogEntity p : prod) {
                        if (dept.equals(p.getDepartment()) && p.getDate() != null && p.getActualUnits() != null) {
                            byDate.merge(p.getDate(), p.getActualUnits(), Integer::sum);
                        }
                    }
                    if (!byDate.isEmpty()) {
                        dailyAvg = byDate.values().stream().mapToInt(Integer::intValue).average().orElse(0.0);
                    }
                }
                double units = shortShare * dailyAvg / 3.0 * 7.0;
                out.put("capacity_affected_pct", v(shortShare * 100.0, "measured", "%", "Share of required workers missing"));
                out.put("units_affected", v(units, "estimate", "vehicles", "Shortage x the shift's share of weekly department output"));
                out.put("financial_impact", v(units * marginPerVehicle * 0.5, "estimate", currency,
                        "Half of lost margin assumed recoverable with overtime"));
            }
            case "demand" -> {
                if (ev.containsKey("quantity")) {
                    double q = ((Number) ev.get("quantity")).doubleValue();
                    double daysToDel = ev.get("days_to_delivery") instanceof Number n ? n.doubleValue() : 0.0;
                    double delay = Math.max(-daysToDel, defaultDelayDays);
                    out.put("orders_at_risk", v(1.0, "measured", "orders", null));
                    out.put("units_affected", v(q, "measured", "vehicles", "Order quantity"));
                    out.put("delivery_delay_days", v(delay, "estimate", "days", "Days past due, or the default delay setting"));
                    out.put("financial_impact", v(q * delay * latePenaltyPerUnitDay, "estimate", currency,
                            "Vehicles x delay days x late-delivery cost"));
                } else {
                    double planned = ev.get("planned_units") instanceof Number n ? n.doubleValue() : 0.0;
                    double actual = ev.get("actual_units") instanceof Number n ? n.doubleValue() : 0.0;
                    double rate = ev.get("achievement_rate") instanceof Number n ? n.doubleValue() : 1.0;
                    double gap = Math.max(planned - actual, 0.0);
                    out.put("units_affected", v(gap, "measured", "vehicles", "Shortfall vs plan over the last 7 days"));
                    out.put("capacity_affected_pct", v((1.0 - rate) * 100.0, "measured", "%", "Output below plan"));
                    out.put("financial_impact", v(gap * marginPerVehicle, "estimate", currency, "Shortfall x margin per vehicle"));
                }
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> summarize(AnalysisResult analysis, Map<String, Object> assumptions) {
        Map<String, Object> a = new LinkedHashMap<>(DEFAULT_ASSUMPTIONS);
        if (assumptions != null) a.putAll(assumptions);

        List<Map<String, Object>> rows = new ArrayList<>();
        double totalUnits = 0.0, totalDowntime = 0.0, totalOrders = 0.0, totalFin = 0.0;
        List<Double> delays = new ArrayList<>();
        Map<String, Map<String, Object>> byCat = new LinkedHashMap<>();

        for (Map<String, Object> r : analysis.risks) {
            if ("low".equals(r.get("severity"))) continue;
            Map<String, Object> imp = riskImpact(r, analysis, a);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", r.get("key"));
            row.put("title", r.get("title"));
            row.put("category", r.get("category"));
            row.put("category_label", r.get("category_label"));
            row.put("severity", r.get("severity"));
            row.put("score", r.get("score"));
            row.put("department", r.get("department"));
            row.put("impact", imp);
            rows.add(row);

            totalUnits += getImpVal(imp, "units_affected");
            totalDowntime += getImpVal(imp, "downtime_hours");
            totalOrders += getImpVal(imp, "orders_at_risk");
            totalFin += getImpVal(imp, "financial_impact");

            Map<String, Object> delMap = (Map<String, Object>) imp.get("delivery_delay_days");
            if (delMap != null && delMap.get("value") instanceof Number n && n.doubleValue() != 0.0) {
                delays.add(n.doubleValue());
            }

            String catLabel = String.valueOf(r.get("category_label"));
            Map<String, Object> catAgg = byCat.computeIfAbsent(catLabel, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("category", k);
                m.put("risks", 0);
                m.put("financial_impact", 0.0);
                m.put("units_affected", 0.0);
                return m;
            });
            catAgg.put("risks", ((Number) catAgg.get("risks")).intValue() + 1);
            catAgg.put("financial_impact", ((Number) catAgg.get("financial_impact")).doubleValue() + getImpVal(imp, "financial_impact"));
            catAgg.put("units_affected", ((Number) catAgg.get("units_affected")).doubleValue() + getImpVal(imp, "units_affected"));
        }

        FactoryData data = dataLoader.getData();
        LocalDate ref = LocalDate.parse(analysis.referenceDate);
        LocalDate cutoff = ref.minusDays(7);
        double weeklyCap = data.getProductionLogs().stream()
                .filter(p -> p.getDate() != null && p.getDate().isAfter(cutoff) && p.getPlannedUnits() != null)
                .mapToDouble(ProductionLogEntity::getPlannedUnits)
                .sum();
        Double capPct = weeklyCap > 0 ? Math.min(totalUnits / weeklyCap * 100.0, 100.0) : null;
        double avgDelay = delays.isEmpty() ? 0.0 : delays.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        String currency = String.valueOf(a.get("currency"));

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("units_affected", v(totalUnits, "estimate", "vehicles", "Sum over medium and high risks (overlaps possible)"));
        totals.put("downtime_hours", v(totalDowntime, "estimate", "hours", "Expected repair time of at-risk machines"));
        totals.put("orders_at_risk", v(totalOrders, "measured", "orders", "Open orders flagged or using a short material"));
        totals.put("avg_delivery_delay_days", v(avgDelay, "estimate", "days", null));
        totals.put("capacity_affected_pct", v(capPct, "estimate", "%", "Units affected vs last 7 days of planned output"));
        totals.put("financial_impact", v(totalFin, "estimate", currency, "Based on the assumptions below"));

        List<Map<String, Object>> sortedByCat = byCat.values().stream()
                .sorted(Comparator.comparingDouble(m -> -((Number) m.get("financial_impact")).doubleValue()))
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reference_date", analysis.referenceDate);
        res.put("assumptions", a);
        res.put("assumption_labels", ASSUMPTION_LABELS);
        res.put("totals", totals);
        res.put("by_category", sortedByCat);
        res.put("risks", rows);
        return res;
    }

    @SuppressWarnings("unchecked")
    private double getImpVal(Map<String, Object> imp, String key) {
        Map<String, Object> item = (Map<String, Object>) imp.get(key);
        if (item != null && item.get("value") instanceof Number n) {
            return n.doubleValue();
        }
        return 0.0;
    }
}
