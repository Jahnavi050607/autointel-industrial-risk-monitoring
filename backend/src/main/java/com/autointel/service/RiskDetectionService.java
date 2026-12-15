package com.autointel.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.autointel.ml.GradientBoostedModel;
import com.autointel.ml.IsolationForestModel;
import com.autointel.ml.RandomForestModel;
import com.autointel.ml.RandomForestModel.LineScore;
import com.autointel.model.InventoryEntity;
import com.autointel.model.MaterialSupplierEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.ProductionOrderEntity;
import com.autointel.model.QualityInspectionEntity;
import com.autointel.model.WorkforceShiftEntity;
import com.autointel.service.DataProcessorService.EnrichedMachine;

@Service
public class RiskDetectionService {

    public static final Map<String, String> CATEGORIES = new LinkedHashMap<>() {{
        put("machine", "Machine downtime & health");
        put("material", "Material delays & shortages");
        put("quality", "Quality deviations");
        put("workforce", "Workforce constraints");
        put("demand", "Demand & production scheduling");
    }};

    public static final Map<String, String> RESPONSIBLE = Map.of(
            "machine", "Maintenance Team",
            "material", "Procurement & Supply Chain",
            "quality", "Quality Control",
            "workforce", "HR & Workforce",
            "demand", "Production Planning"
    );

    public static class AnalysisResult {
        public String referenceDate;
        public List<Map<String, Object>> risks;
        public Map<String, Object> models;
        public List<EnrichedMachine> machines;
        public Map<String, LineScore> lineScores;
        public Map<String, Double> orderDelayProbs;
        public double duration;
        public Instant loadedAt;
    }

    private final DataLoaderService dataLoader;
    private final DataProcessorService processor;
    private final IsolationForestModel isolationForest;
    private final RandomForestModel randomForest;
    private final GradientBoostedModel xgboost;

    private final Object lock = new Object();
    private volatile Instant cachedStamp;
    private volatile AnalysisResult cachedResult;

    public RiskDetectionService(
            DataLoaderService dataLoader,
            DataProcessorService processor,
            IsolationForestModel isolationForest,
            RandomForestModel randomForest,
            GradientBoostedModel xgboost) {
        this.dataLoader = dataLoader;
        this.processor = processor;
        this.isolationForest = isolationForest;
        this.randomForest = randomForest;
        this.xgboost = xgboost;
    }

    public boolean hasCache() {
        return cachedResult != null;
    }

    public AnalysisResult runAnalysis(boolean force) {
        FactoryData data = dataLoader.getData();
        synchronized (lock) {
            if (!force && cachedResult != null && cachedStamp != null && cachedStamp.equals(data.getLoadedAt())) {
                return cachedResult;
            }
            long t0 = System.nanoTime();
            LocalDate ref = processor.referenceDate(data);
            List<ProductionLogEntity> prod = data.getProductionLogs();
            List<EnrichedMachine> machines = processor.machinesEnriched(data, ref);

            Map<String, Object> models = new LinkedHashMap<>();
            if (!machines.isEmpty()) {
                models.put("isolation_forest", isolationForest.run(machines, 0.1));
            } else {
                models.put("isolation_forest", Map.of(
                        "model", "Isolation Forest",
                        "status", "skipped",
                        "reason", "Machine Status data not loaded."
                ));
            }

            var rfRes = randomForest.run(prod, machines, data.getWorkforceShifts(), data.getMaintenanceRecords());
            models.put("random_forest", rfRes.metadata());

            var xgbRes = xgboost.run(data.getProductionOrders(), data.getInventory(),
                    data.getMaterialSupplier(), data.getWorkforceShifts(), ref);
            models.put("xgboost", xgbRes.metadata());

            List<Map<String, Object>> risks = new ArrayList<>();
            if (!machines.isEmpty()) {
                risks.addAll(machineRisks(machines, ref));
            }
            risks.addAll(materialRisks(data.getInventory(), data.getMaterialSupplier(), ref));
            risks.addAll(qualityRisks(data.getQualityInspection(), prod, ref, 14));
            risks.addAll(workforceRisks(data.getWorkforceShifts(), ref, 7));
            risks.addAll(demandRisks(prod, rfRes.lineScores(), data.getProductionOrders(), xgbRes.delayProbabilities(), ref, models, 7));

            risks.sort((a, b) -> Double.compare(((Number) b.get("score")).doubleValue(), ((Number) a.get("score")).doubleValue()));

            AnalysisResult res = new AnalysisResult();
            res.referenceDate = ref.toString();
            res.risks = risks;
            res.models = models;
            res.machines = machines;
            res.lineScores = rfRes.lineScores();
            res.orderDelayProbs = xgbRes.delayProbabilities();
            res.duration = Math.round(((System.nanoTime() - t0) / 1e9) * 100.0) / 100.0;
            res.loadedAt = data.getLoadedAt();

            cachedStamp = data.getLoadedAt();
            cachedResult = res;
            return res;
        }
    }

    private List<Map<String, Object>> machineRisks(List<EnrichedMachine> machines, LocalDate ref) {
        List<Map<String, Object>> risks = new ArrayList<>();
        boolean synth = machines.stream().anyMatch(m -> "synthetic".equalsIgnoreCase(m.entity.getDataSource()));
        for (EnrichedMachine m : machines) {
            var r = m.entity;
            double score = 0.0;
            List<String> reasons = new ArrayList<>();
            List<String> methods = new ArrayList<>();

            double temp = r.getTemperature() != null ? r.getTemperature() : 0.0;
            double vib = r.getVibration() != null ? r.getVibration() : 0.0;
            String status = r.getMachineStatus() != null ? r.getMachineStatus() : "";

            if (temp > 85) {
                score += 30;
                reasons.add(String.format(Locale.US, "temperature %.1f°C is above the 85°C limit", temp));
            } else if (temp > 80) {
                score += 15;
                reasons.add(String.format(Locale.US, "temperature %.1f°C is close to the 85°C limit", temp));
            }
            if (vib > 7) {
                score += 30;
                reasons.add(String.format(Locale.US, "vibration %.2f mm/s is above the 7 mm/s limit", vib));
            } else if (vib > 6) {
                score += 18;
                reasons.add(String.format(Locale.US, "vibration %.2f mm/s is above the 6 mm/s warning level", vib));
            }
            if ("down".equalsIgnoreCase(status)) {
                score += 30;
                reasons.add("machine status is Down");
            } else if ("warning".equalsIgnoreCase(status)) {
                score += 15;
                reasons.add("machine status is Warning");
            }
            if (m.daysOverdue > 0) {
                score += Math.min(25.0, 8.0 + m.daysOverdue / 2.0);
                reasons.add("maintenance overdue by " + m.daysOverdue + " days");
            }
            if (!reasons.isEmpty()) methods.add("rules");
            if (m.isAnomaly && m.anomalyScore != null) {
                score += 15.0 * (m.anomalyScore / 100.0) + 5.0;
                reasons.add(String.format(Locale.US, "Isolation Forest marks its readings as unusual (anomaly score %.0f/100)", m.anomalyScore));
                methods.add("isolation_forest");
            }
            if (score >= 35) {
                String type = r.getMachineType() != null ? r.getMachineType() : "machine";
                Map<String, Object> ev = new LinkedHashMap<>();
                ev.put("temperature", r.getTemperature());
                ev.put("vibration", r.getVibration());
                ev.put("machine_status", status);
                ev.put("days_overdue", m.daysOverdue);
                ev.put("anomaly_score", m.anomalyScore);
                ev.put("production_line", r.getProductionLine());

                risks.add(makeRisk("machine", r.getMachineId(),
                        r.getMachineId() + " (" + type + ") at risk of downtime",
                        score, cap(String.join("; ", reasons)) + ".", m.department,
                        List.of(r.getMachineId(), r.getProductionLine()),
                        String.join(" + ", methods), ref, ev, null, synth));
            }
        }
        return risks;
    }

    private List<Map<String, Object>> materialRisks(List<InventoryEntity> inv, List<MaterialSupplierEntity> dl, LocalDate ref) {
        List<Map<String, Object>> risks = new ArrayList<>();
        if (!inv.isEmpty()) {
            boolean synth = inv.stream().anyMatch(i -> "synthetic".equalsIgnoreCase(i.getDataSource()));
            for (InventoryEntity r : inv) {
                double avail = r.getAvailableQuantity() != null ? r.getAvailableQuantity() : 0.0;
                double res = r.getReservedQuantity() != null ? r.getReservedQuantity() : 0.0;
                double min = r.getMinimumStockLevel() != null ? r.getMinimumStockLevel() : 0.0;
                double free = avail - res;
                if (free < min) {
                    double cover = min > 0 ? free / min : 0.0;
                    double score = 40.0 + (1.0 - Math.max(cover, 0.0)) * 55.0;
                    String name = r.getMaterialName() != null ? r.getMaterialName() : r.getMaterialId();
                    Map<String, Object> ev = new LinkedHashMap<>();
                    ev.put("available_quantity", avail);
                    ev.put("reserved_quantity", res);
                    ev.put("minimum_stock_level", min);
                    ev.put("free_stock", free);
                    String reason = String.format(Locale.US,
                            "Free stock (%.0f = %.0f available - %.0f reserved) is below the minimum level of %.0f (%.0f%% of minimum).",
                            free, avail, res, min, cover * 100.0);
                    risks.add(makeRisk("material", "stock:" + r.getMaterialId(), "Low stock: " + name,
                            score, reason, r.getDepartment(), List.of(r.getMaterialId()),
                            "rules", ref, ev, null, synth));
                }
            }
        }
        if (!dl.isEmpty()) {
            boolean synth = dl.stream().anyMatch(d -> "synthetic".equalsIgnoreCase(d.getDataSource()));
            Map<String, List<MaterialSupplierEntity>> byMat = dl.stream()
                    .filter(d -> d.getMaterialId() != null)
                    .collect(Collectors.groupingBy(MaterialSupplierEntity::getMaterialId, LinkedHashMap::new, Collectors.toList()));
            for (var entry : byMat.entrySet()) {
                String mat = entry.getKey();
                List<MaterialSupplierEntity> g = entry.getValue();
                long overdueCount = 0;
                long overdueDaysSum = 0;
                long maxOverdueDays = 0;
                List<Long> lateDaysList = new ArrayList<>();
                for (MaterialSupplierEntity d : g) {
                    if (d.getActualDeliveryDate() == null && d.getExpectedDeliveryDate() != null
                            && d.getExpectedDeliveryDate().isBefore(ref)) {
                        long od = ChronoUnit.DAYS.between(d.getExpectedDeliveryDate(), ref);
                        overdueCount++;
                        overdueDaysSum += od;
                        if (od > maxOverdueDays) maxOverdueDays = od;
                    }
                    if (d.getActualDeliveryDate() != null && d.getExpectedDeliveryDate() != null) {
                        long ld = Math.max(0, ChronoUnit.DAYS.between(d.getExpectedDeliveryDate(), d.getActualDeliveryDate()));
                        if (ld > 0) lateDaysList.add(ld);
                    }
                }
                double lateShare = (double) lateDaysList.size() / g.size();
                if (overdueCount > 0 || lateShare >= 0.4) {
                    double score = 30.0 + Math.min(40.0, overdueDaysSum * 4.0) + lateShare * 30.0;
                    MaterialSupplierEntity first = g.get(0);
                    String name = first.getMaterialName() != null ? first.getMaterialName() : mat;
                    List<String> parts = new ArrayList<>();
                    if (overdueCount > 0) {
                        parts.add(overdueCount + " delivery(ies) not received, up to " + maxOverdueDays + " days past the expected date");
                    }
                    if (lateShare >= 0.4) {
                        parts.add(String.format(Locale.US, "%.0f%% of past deliveries from %s arrived late",
                                lateShare * 100.0, first.getSupplierId()));
                    }
                    double avgLate = lateDaysList.isEmpty() ? 0.0
                            : lateDaysList.stream().mapToLong(Long::longValue).average().orElse(0.0);
                    Map<String, Object> ev = new LinkedHashMap<>();
                    ev.put("supplier_id", first.getSupplierId());
                    ev.put("overdue_deliveries", overdueCount);
                    ev.put("late_share", Math.round(lateShare * 100.0) / 100.0);
                    ev.put("avg_late_days", Math.round(avgLate * 10.0) / 10.0);

                    List<String> aff = new ArrayList<>();
                    aff.add(mat);
                    if (first.getSupplierId() != null) aff.add(first.getSupplierId());
                    risks.add(makeRisk("material", "supplier:" + mat, "Supplier delay: " + name,
                            score, cap(String.join("; ", parts)) + ".", first.getDepartment(),
                            aff, "rules", ref, ev, null, synth));
                }
            }
        }
        return risks;
    }

    private List<Map<String, Object>> qualityRisks(List<QualityInspectionEntity> q, List<ProductionLogEntity> prod, LocalDate ref, int window) {
        List<Map<String, Object>> risks = new ArrayList<>();
        if (q.isEmpty()) return risks;
        boolean synth = q.stream().anyMatch(x -> "synthetic".equalsIgnoreCase(x.getDataSource()));
        LocalDate cutoff = ref.minusDays(window);
        Map<String, String> lineDept = processor.lineToDepartment(dataLoader.getData());

        Map<String, List<QualityInspectionEntity>> byLine = q.stream()
                .filter(x -> x.getDate() != null && x.getDate().isAfter(cutoff) && x.getProductionLine() != null)
                .collect(Collectors.groupingBy(QualityInspectionEntity::getProductionLine, LinkedHashMap::new, Collectors.toList()));

        for (var entry : byLine.entrySet()) {
            String line = entry.getKey();
            List<QualityInspectionEntity> g = entry.getValue();
            int inspected = g.stream().mapToInt(x -> x.getInspectedUnits() != null ? x.getInspectedUnits() : 0).sum();
            int defects = g.stream().mapToInt(x -> x.getDefectiveUnits() != null ? x.getDefectiveUnits() : 0).sum();
            double rate = inspected > 0 ? (double) defects / inspected : 0.0;
            if (rate > 0.03) {
                double score = 35.0 + Math.min(60.0, (rate - 0.03) * 1200.0);
                Map<String, Integer> byType = new HashMap<>();
                for (QualityInspectionEntity item : g) {
                    if (item.getDefectiveUnits() != null && item.getDefectiveUnits() > 0 && item.getDefectType() != null) {
                        byType.merge(item.getDefectType(), item.getDefectiveUnits(), Integer::sum);
                    }
                }
                var topOpt = byType.entrySet().stream().max(Map.Entry.comparingByValue());
                String topTxt = topOpt.map(e -> " Most common: " + e.getKey() + " (" + e.getValue() + " units).").orElse("");
                String reason = String.format(Locale.US,
                        "Defect rate is %.1f%% over the last %d days (%d of %d units), above the 3%% threshold.%s",
                        rate * 100.0, window, defects, inspected, topTxt);
                Map<String, Object> ev = new LinkedHashMap<>();
                ev.put("defect_rate", Math.round(rate * 10000.0) / 10000.0);
                ev.put("defective_units", defects);
                ev.put("inspected_units", inspected);
                ev.put("window_days", window);
                risks.add(makeRisk("quality", line, "Defect rate rising on " + line,
                        score, reason, lineDept.get(line), List.of(line), "rules", ref, ev, null, synth));
            }
        }
        return risks;
    }

    private List<Map<String, Object>> workforceRisks(List<WorkforceShiftEntity> w, LocalDate ref, int window) {
        List<Map<String, Object>> risks = new ArrayList<>();
        if (w.isEmpty()) return risks;
        boolean synth = w.stream().anyMatch(x -> "synthetic".equalsIgnoreCase(x.getDataSource()));
        LocalDate cutoff = ref.minusDays(window);

        Map<String, List<WorkforceShiftEntity>> groups = new LinkedHashMap<>();
        for (WorkforceShiftEntity item : w) {
            if (item.getDate() != null && !item.getDate().isAfter(cutoff)) continue;
            if (item.getDepartment() == null || item.getShift() == null) continue;
            groups.computeIfAbsent(item.getDepartment() + "|" + item.getShift(), k -> new ArrayList<>()).add(item);
        }

        for (List<WorkforceShiftEntity> g : groups.values()) {
            String dept = g.get(0).getDepartment();
            String shift = g.get(0).getShift();
            int availSum = g.stream().mapToInt(x -> x.getAvailableWorkers() != null ? x.getAvailableWorkers() : 0).sum();
            int reqSum = g.stream().mapToInt(x -> x.getRequiredWorkers() != null ? x.getRequiredWorkers() : 0).sum();
            int absSum = g.stream().mapToInt(x -> x.getAbsentWorkers() != null ? x.getAbsentWorkers() : 0).sum();
            double ratio = (double) availSum / Math.max(reqSum, 1);
            double worst = 1.0;
            for (WorkforceShiftEntity x : g) {
                if (x.getRequiredWorkers() != null && x.getRequiredWorkers() > 0 && x.getAvailableWorkers() != null) {
                    worst = Math.min(worst, (double) x.getAvailableWorkers() / x.getRequiredWorkers());
                }
            }
            if (ratio < 0.92 || worst < 0.8) {
                double score = 30.0 + (0.95 - ratio) * 400.0 + (worst < 0.8 ? 15.0 : 0.0);
                String reason = String.format(Locale.US,
                        "Only %.0f%% of required workers were available over the last %d days (worst day %.0f%%); %d absences.",
                        ratio * 100.0, window, worst * 100.0, absSum);
                Map<String, Object> ev = new LinkedHashMap<>();
                ev.put("availability", Math.round(ratio * 1000.0) / 1000.0);
                ev.put("worst_day", Math.round(worst * 1000.0) / 1000.0);
                ev.put("absences", absSum);
                ev.put("window_days", window);
                risks.add(makeRisk("workforce", dept + ":" + shift,
                        "Understaffed " + shift + " shift in " + dept,
                        score, reason, dept, List.of(dept + " / " + shift), "rules", ref, ev, null, synth));
            }
        }
        return risks;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> demandRisks(
            List<ProductionLogEntity> prod,
            Map<String, LineScore> lineScores,
            List<ProductionOrderEntity> orders,
            Map<String, Double> orderProbs,
            LocalDate ref,
            Map<String, Object> models,
            int window) {
        List<Map<String, Object>> risks = new ArrayList<>();
        if (!prod.isEmpty()) {
            LocalDate cutoff = ref.minusDays(window);
            Map<String, List<ProductionLogEntity>> byLine = prod.stream()
                    .filter(p -> p.getDate() != null && p.getDate().isAfter(cutoff) && p.getProductionLine() != null)
                    .collect(Collectors.groupingBy(ProductionLogEntity::getProductionLine, LinkedHashMap::new, Collectors.toList()));
            Map<String, Object> rfMeta = (Map<String, Object>) models.get("random_forest");
            Map<String, Object> rfMetrics = rfMeta != null ? (Map<String, Object>) rfMeta.get("metrics") : null;
            String rfVerdict = rfMetrics != null ? String.valueOf(rfMetrics.get("verdict")) : null;
            boolean useRf = "useful".equals(rfVerdict) || "weak".equals(rfVerdict);

            for (var entry : byLine.entrySet()) {
                String line = entry.getKey();
                List<ProductionLogEntity> g = entry.getValue();
                int actual = g.stream().mapToInt(p -> p.getActualUnits() != null ? p.getActualUnits() : 0).sum();
                int planned = g.stream().mapToInt(p -> p.getPlannedUnits() != null ? p.getPlannedUnits() : 0).sum();
                double rate = (double) actual / Math.max(planned, 1);
                LineScore ls = lineScores.get(line);
                Double ml = ls != null ? ls.riskScore() : null;
                if (rate < 0.88) {
                    double score = 30.0 + (0.95 - rate) * 250.0;
                    Double conf = null;
                    String method = "rules";
                    String reason = String.format(Locale.US,
                            "Output was %.0f%% of plan over the last %d days (%d of %d units).",
                            rate * 100.0, window, actual, planned);
                    if (ml != null && useRf) {
                        score = 0.75 * score + 0.25 * ml;
                        conf = ls.pHigh();
                        method = "rules + random_forest";
                        reason += String.format(Locale.US,
                                " Random Forest gives the next run a %.0f%% chance of falling below 85%% of plan.", conf * 100.0);
                    }
                    Map<String, Object> ev = new LinkedHashMap<>();
                    ev.put("achievement_rate", Math.round(rate * 1000.0) / 1000.0);
                    ev.put("planned_units", planned);
                    ev.put("actual_units", actual);
                    ev.put("rf_risk_score", ml);
                    risks.add(makeRisk("demand", "line:" + line, "Production shortfall on " + line,
                            score, reason, g.get(0).getDepartment(), List.of(line), method, ref, ev, conf, false));
                }
            }
        }

        if (!orders.isEmpty()) {
            boolean synth = orders.stream().anyMatch(o -> "synthetic".equalsIgnoreCase(o.getDataSource()));
            Map<String, Object> xgbMeta = (Map<String, Object>) models.get("xgboost");
            Map<String, Object> xgbMetrics = xgbMeta != null ? (Map<String, Object>) xgbMeta.get("metrics") : null;
            String xgbVerdict = xgbMetrics != null ? String.valueOf(xgbMetrics.get("verdict")) : null;
            boolean useXgb = "useful".equals(xgbVerdict) || "weak".equals(xgbVerdict);

            for (ProductionOrderEntity r : orders) {
                if ("completed".equalsIgnoreCase(r.getOrderStatus())) continue;
                Double prob = orderProbs.get(r.getOrderId());
                boolean already = "delayed".equalsIgnoreCase(r.getOrderStatus());
                long daysLeft = r.getPlannedDeliveryDate() != null
                        ? ChronoUnit.DAYS.between(ref, r.getPlannedDeliveryDate()) : 0L;
                if (already && daysLeft < -21) continue;

                double score = 0.0;
                List<String> parts = new ArrayList<>();
                Set<String> methods = new LinkedHashSet<>();

                if (already) {
                    score += 55;
                    parts.add("order is already marked Delayed");
                    methods.add("rules");
                }
                if (daysLeft >= 0 && daysLeft <= 7 && "scheduled".equalsIgnoreCase(r.getOrderStatus())) {
                    score += 30;
                    parts.add("delivery is due in " + daysLeft + " days but production has not started");
                    methods.add("rules");
                }
                if (daysLeft < 0 && !already) {
                    score += 45;
                    parts.add("planned delivery date passed " + (-daysLeft) + " days ago");
                    methods.add("rules");
                }
                if (useXgb && prob != null && prob >= 0.5) {
                    score += 40.0 * prob;
                    parts.add(String.format(Locale.US, "XGBoost delay probability %.0f%%", prob * 100.0));
                    methods.add("xgboost");
                }
                if (score >= 35) {
                    if ("high".equalsIgnoreCase(r.getPriority()) || "critical".equalsIgnoreCase(r.getPriority())) {
                        score += 10;
                    }
                    int qty = r.getQuantity() != null ? r.getQuantity() : 0;
                    String reason = cap(String.join("; ", parts)) + ". Priority " + r.getPriority() + ", "
                            + qty + " x " + r.getProduct() + ", due " + r.getPlannedDeliveryDate() + ".";
                    Map<String, Object> ev = new LinkedHashMap<>();
                    ev.put("quantity", qty);
                    ev.put("priority", r.getPriority());
                    ev.put("order_status", r.getOrderStatus());
                    ev.put("days_to_delivery", daysLeft);
                    ev.put("delay_probability", prob);
                    List<String> aff = new ArrayList<>();
                    aff.add(r.getOrderId());
                    if (r.getKeyMaterialId() != null) aff.add(r.getKeyMaterialId());
                    risks.add(makeRisk("demand", "order:" + r.getOrderId(),
                            "Order " + r.getOrderId() + " for " + r.getCustomer() + " at risk",
                            score, reason, "Final Assembly", aff, String.join(" + ", methods),
                            ref, ev, prob, synth));
                }
            }
        }
        return risks;
    }

    private Map<String, Object> makeRisk(
            String category, String key, String title, double rawScore,
            String reason, String department, List<String> affected,
            String method, LocalDate ref, Map<String, Object> evidence,
            Double confidence, boolean synthetic) {
        double score = Math.round(Math.min(Math.max(rawScore, 0.0), 100.0) * 10.0) / 10.0;
        String sev = score >= 70 ? "high" : (score >= 40 ? "medium" : "low");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("key", category + ":" + key);
        map.put("category", category);
        map.put("category_label", CATEGORIES.get(category));
        map.put("title", title);
        map.put("score", score);
        map.put("severity", sev);
        map.put("confidence", confidence != null ? Math.round(confidence * 100.0) / 100.0 : null);
        map.put("reason", reason);
        map.put("department", department);
        map.put("responsible_department", RESPONSIBLE.get(category));
        map.put("affected", affected.stream().filter(x -> x != null && !x.isBlank()).toList());
        map.put("method", method);
        map.put("detected_at", ref.toString());
        map.put("evidence", evidence);
        map.put("synthetic_data", synthetic);
        return map;
    }

    private String cap(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
