package com.autointel.controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.model.InventoryEntity;
import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.MaterialSupplierEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.QualityInspectionEntity;
import com.autointel.model.WorkforceShiftEntity;
import com.autointel.service.DataLoaderService;
import com.autointel.service.DataProcessorService;
import com.autointel.service.DataProcessorService.EnrichedMachine;
import com.autointel.service.FactoryData;
import com.autointel.service.PipelineService;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@RestController
@RequestMapping("/api/factory")
public class FactoryController {

    private final PipelineService pipeline;
    private final DataLoaderService dataLoader;
    private final DataProcessorService processor;

    public FactoryController(PipelineService pipeline, DataLoaderService dataLoader, DataProcessorService processor) {
        this.pipeline = pipeline;
        this.dataLoader = dataLoader;
        this.processor = processor;
    }

    @GetMapping("/filters")
    public Map<String, Object> filters() {
        List<ProductionLogEntity> prod = dataLoader.getData().getProductionLogs();
        if (prod.isEmpty()) {
            return Map.of("departments", List.of(), "lines", List.of(), "min_date", null, "max_date", null);
        }
        Set<String> depts = new TreeSet<>();
        Map<String, String> lineDept = new TreeMap<>();
        LocalDate min = null, max = null;
        for (ProductionLogEntity p : prod) {
            if (p.getDepartment() != null) depts.add(p.getDepartment());
            if (p.getProductionLine() != null) lineDept.putIfAbsent(p.getProductionLine(), p.getDepartment());
            if (p.getDate() != null) {
                if (min == null || p.getDate().isBefore(min)) min = p.getDate();
                if (max == null || p.getDate().isAfter(max)) max = p.getDate();
            }
        }
        List<Map<String, Object>> lines = lineDept.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("production_line", e.getKey());
                    m.put("department", e.getValue());
                    return m;
                })
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("departments", new ArrayList<>(depts));
        res.put("lines", lines);
        res.put("min_date", min != null ? min.toString() : null);
        res.put("max_date", max != null ? max.toString() : null);
        return res;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String line,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {
        AnalysisResult analysis = pipeline.ensureReady();
        FactoryData data = dataLoader.getData();
        Map<String, String> lineDept = processor.lineToDepartment(data);

        LocalDate s = (start != null && !start.isBlank()) ? LocalDate.parse(start) : null;
        LocalDate e = (end != null && !end.isBlank()) ? LocalDate.parse(end) : null;

        // Production logs filtered
        List<ProductionLogEntity> pList = data.getProductionLogs().stream()
                .filter(p -> inDate(p.getDate(), s, e))
                .filter(p -> matchPlace(p.getProductionLine(), p.getDepartment(), department, line, lineDept))
                .toList();

        // Line performance
        Map<String, List<ProductionLogEntity>> byLine = pList.stream()
                .filter(p -> p.getProductionLine() != null)
                .collect(Collectors.groupingBy(ProductionLogEntity::getProductionLine));
        List<Map<String, Object>> perf = new ArrayList<>();
        for (var entry : byLine.entrySet()) {
            List<ProductionLogEntity> g = entry.getValue();
            long planned = g.stream().mapToLong(x -> x.getPlannedUnits() != null ? x.getPlannedUnits() : 0).sum();
            long actual = g.stream().mapToLong(x -> x.getActualUnits() != null ? x.getActualUnits() : 0).sum();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("production_line", entry.getKey());
            m.put("department", g.get(0).getDepartment());
            m.put("runs", g.size());
            m.put("planned", planned);
            m.put("actual", actual);
            m.put("achievement_rate", planned > 0 ? Math.round((double) actual / planned * 1000.0) / 1000.0 : 0.0);
            perf.add(m);
        }
        perf.sort(Comparator.comparingDouble(m -> ((Number) m.get("achievement_rate")).doubleValue()));

        // Daily production
        Map<LocalDate, long[]> byDate = new TreeMap<>();
        for (ProductionLogEntity p : pList) {
            if (p.getDate() == null) continue;
            long[] agg = byDate.computeIfAbsent(p.getDate(), k -> new long[2]);
            agg[0] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            agg[1] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }
        List<Map<String, Object>> daily = byDate.entrySet().stream()
                .map(en -> Map.<String, Object>of("date", en.getKey().toString(), "planned", en.getValue()[0], "actual", en.getValue()[1]))
                .toList();

        // Shift production
        Map<String, long[]> byShiftMap = new LinkedHashMap<>();
        for (ProductionLogEntity p : pList) {
            if (p.getShift() == null) continue;
            long[] agg = byShiftMap.computeIfAbsent(p.getShift(), k -> new long[2]);
            agg[0] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            agg[1] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }
        List<Map<String, Object>> byShift = byShiftMap.entrySet().stream()
                .map(en -> Map.<String, Object>of("shift", en.getKey(), "planned", en.getValue()[0], "actual", en.getValue()[1]))
                .toList();

        // Machines
        List<EnrichedMachine> machines = analysis.machines.stream()
                .filter(m -> matchPlace(m.entity.getProductionLine(), m.department, department, line, lineDept))
                .toList();
        Set<String> machineIds = machines.stream().map(m -> m.entity.getMachineId()).collect(Collectors.toSet());

        // Maintenance
        List<Map<String, Object>> maint = data.getMaintenanceRecords().stream()
                .filter(m -> machines.isEmpty() || machineIds.contains(m.getMachineId()))
                .filter(m -> inDate(m.getMaintenanceDate(), s, e))
                .sorted(Comparator.comparing(MaintenanceRecordEntity::getMaintenanceDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(200)
                .map(m -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("maintenance_id", m.getMaintenanceId());
                    map.put("machine_id", m.getMachineId());
                    map.put("maintenance_date", m.getMaintenanceDate() != null ? m.getMaintenanceDate().toString() : null);
                    map.put("maintenance_type", m.getMaintenanceType());
                    map.put("downtime_hours", m.getDowntimeHours());
                    map.put("maintenance_status", m.getMaintenanceStatus());
                    return map;
                })
                .toList();

        // Inventory
        List<Map<String, Object>> inv = data.getInventory().stream()
                .filter(i -> matchPlace(null, i.getDepartment(), department, line, lineDept))
                .map(i -> {
                    double avail = i.getAvailableQuantity() != null ? i.getAvailableQuantity() : 0.0;
                    double res = i.getReservedQuantity() != null ? i.getReservedQuantity() : 0.0;
                    double min = i.getMinimumStockLevel() != null ? i.getMinimumStockLevel() : 0.0;
                    double free = avail - res;
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("inventory_id", i.getInventoryId());
                    map.put("material_id", i.getMaterialId());
                    map.put("material_name", i.getMaterialName());
                    map.put("department", i.getDepartment());
                    map.put("available_quantity", avail);
                    map.put("minimum_stock_level", min);
                    map.put("reserved_quantity", res);
                    map.put("free_stock", free);
                    map.put("below_minimum", free < min);
                    return map;
                })
                .toList();

        // Deliveries
        List<MaterialSupplierEntity> dlList = data.getMaterialSupplier().stream()
                .filter(d -> inDate(d.getExpectedDeliveryDate(), s, e))
                .filter(d -> matchPlace(null, d.getDepartment(), department, line, lineDept))
                .sorted(Comparator.comparing(MaterialSupplierEntity::getExpectedDeliveryDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        List<Map<String, Object>> deliveries = dlList.stream().map(d -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("delivery_id", d.getDeliveryId());
            map.put("material_id", d.getMaterialId());
            map.put("supplier_id", d.getSupplierId());
            map.put("material_name", d.getMaterialName());
            map.put("department", d.getDepartment());
            map.put("expected_delivery_date", d.getExpectedDeliveryDate() != null ? d.getExpectedDeliveryDate().toString() : null);
            map.put("actual_delivery_date", d.getActualDeliveryDate() != null ? d.getActualDeliveryDate().toString() : null);
            map.put("supplier_status", d.getSupplierStatus());
            return map;
        }).toList();

        Map<String, Integer> dlStatusMap = new LinkedHashMap<>();
        for (MaterialSupplierEntity d : dlList) {
            if (d.getSupplierStatus() != null) dlStatusMap.merge(d.getSupplierStatus(), 1, Integer::sum);
        }
        List<Map<String, Object>> deliveryStatus = dlStatusMap.entrySet().stream()
                .map(en -> Map.<String, Object>of("status", en.getKey(), "count", en.getValue()))
                .toList();

        // Quality
        List<QualityInspectionEntity> qList = data.getQualityInspection().stream()
                .filter(q -> inDate(q.getDate(), s, e))
                .filter(q -> matchPlace(q.getProductionLine(), null, department, line, lineDept))
                .toList();
        Map<String, long[]> qByLine = new HashMap<>();
        Map<String, Long> defectTypesMap = new HashMap<>();
        for (QualityInspectionEntity q : qList) {
            if (q.getProductionLine() != null) {
                long[] a = qByLine.computeIfAbsent(q.getProductionLine(), k -> new long[2]);
                a[0] += q.getInspectedUnits() != null ? q.getInspectedUnits() : 0;
                a[1] += q.getDefectiveUnits() != null ? q.getDefectiveUnits() : 0;
            }
            if (q.getDefectiveUnits() != null && q.getDefectiveUnits() > 0 && q.getDefectType() != null) {
                defectTypesMap.merge(q.getDefectType(), (long) q.getDefectiveUnits(), Long::sum);
            }
        }
        List<Map<String, Object>> qline = new ArrayList<>();
        for (var entry : qByLine.entrySet()) {
            long insp = entry.getValue()[0], def = entry.getValue()[1];
            double rate = insp > 0 ? Math.round((double) def / insp * 10000.0) / 10000.0 : 0.0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("production_line", entry.getKey());
            m.put("inspected", insp);
            m.put("defective", def);
            m.put("defect_rate", rate);
            qline.add(m);
        }
        qline.sort((a, b) -> Double.compare(((Number) b.get("defect_rate")).doubleValue(), ((Number) a.get("defect_rate")).doubleValue()));

        List<Map<String, Object>> defects = defectTypesMap.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .map(en -> Map.<String, Object>of("defect_type", en.getKey(), "defective_units", en.getValue()))
                .toList();

        // Workforce
        List<WorkforceShiftEntity> wList = data.getWorkforceShifts().stream()
                .filter(w -> inDate(w.getDate(), s, e))
                .filter(w -> matchPlace(null, w.getDepartment(), department, line, lineDept))
                .toList();
        Map<String, long[]> wAgg = new LinkedHashMap<>();
        for (WorkforceShiftEntity w : wList) {
            if (w.getDepartment() == null || w.getShift() == null) continue;
            long[] a = wAgg.computeIfAbsent(w.getDepartment() + "|" + w.getShift(), k -> new long[3]);
            a[0] += w.getRequiredWorkers() != null ? w.getRequiredWorkers() : 0;
            a[1] += w.getAvailableWorkers() != null ? w.getAvailableWorkers() : 0;
            a[2] += w.getAbsentWorkers() != null ? w.getAbsentWorkers() : 0;
        }
        List<Map<String, Object>> wsum = new ArrayList<>();
        for (var entry : wAgg.entrySet()) {
            String[] parts = entry.getKey().split("\\|", 2);
            long[] a = entry.getValue();
            double avail = a[0] > 0 ? Math.round((double) a[1] / a[0] * 1000.0) / 1000.0 : 0.0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("department", parts[0]);
            m.put("shift", parts[1]);
            m.put("required", a[0]);
            m.put("available", a[1]);
            m.put("absent", a[2]);
            m.put("availability", avail);
            wsum.add(m);
        }

        Map<String, Object> filterOut = new LinkedHashMap<>();
        filterOut.put("department", department);
        filterOut.put("line", line);
        filterOut.put("start", start);
        filterOut.put("end", end);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("filters", filterOut);
        res.put("line_performance", perf);
        res.put("daily_production", daily);
        res.put("shift_production", byShift);
        res.put("machines", machines.stream().map(EnrichedMachine::toMap).toList());
        res.put("maintenance", maint);
        res.put("inventory", inv);
        res.put("deliveries", deliveries);
        res.put("delivery_status", deliveryStatus);
        res.put("quality_by_line", qline);
        res.put("defect_types", defects);
        res.put("workforce", wsum);
        return res;
    }

    private boolean inDate(LocalDate d, LocalDate s, LocalDate e) {
        if (d == null) return true;
        if (s != null && d.isBefore(s)) return false;
        if (e != null && d.isAfter(e)) return false;
        return true;
    }

    private boolean matchPlace(String rowLine, String rowDept, String filterDept, String filterLine, Map<String, String> lineDept) {
        if (filterDept != null && !filterDept.isBlank()) {
            String resolved = rowDept != null ? rowDept : (rowLine != null ? lineDept.get(rowLine) : null);
            if (!filterDept.equals(resolved)) return false;
        }
        if (filterLine != null && !filterLine.isBlank()) {
            if (rowLine != null && !filterLine.equals(rowLine)) return false;
        }
        return true;
    }
}
