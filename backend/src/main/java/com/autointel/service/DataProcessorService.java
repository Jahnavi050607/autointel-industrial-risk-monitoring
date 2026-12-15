package com.autointel.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.autointel.model.MachineStatusEntity;
import com.autointel.model.ProductionLogEntity;

@Service
public class DataProcessorService {

    public static class EnrichedMachine {
        public final MachineStatusEntity entity;
        public final String department;
        public final long daysSinceMaintenance;
        public final int maintenanceIntervalDays;
        public final long daysOverdue;
        public final boolean overdue;
        public Double anomalyScore;
        public boolean isAnomaly;

        public EnrichedMachine(MachineStatusEntity entity, String department, long daysSinceMaintenance,
                int maintenanceIntervalDays, long daysOverdue) {
            this.entity = entity;
            this.department = department;
            this.daysSinceMaintenance = daysSinceMaintenance;
            this.maintenanceIntervalDays = maintenanceIntervalDays;
            this.daysOverdue = daysOverdue;
            this.overdue = daysOverdue > 0;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("machine_id", entity.getMachineId());
            m.put("production_line", entity.getProductionLine());
            m.put("department", department);
            m.put("machine_type", entity.getMachineType());
            m.put("temperature", entity.getTemperature());
            m.put("vibration", entity.getVibration());
            m.put("operating_hours", entity.getOperatingHours());
            m.put("machine_status", entity.getMachineStatus());
            m.put("last_maintenance_date", entity.getLastMaintenanceDate() != null ? entity.getLastMaintenanceDate().toString() : null);
            m.put("days_overdue", daysOverdue);
            m.put("anomaly_score", anomalyScore);
            m.put("is_anomaly", isAnomaly);
            return m;
        }
    }

    public LocalDate referenceDate(FactoryData data) {
        return data.getProductionLogs().stream()
                .map(ProductionLogEntity::getDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now());
    }

    public Map<String, String> lineToDepartment(FactoryData data) {
        Map<String, String> map = new HashMap<>();
        for (ProductionLogEntity p : data.getProductionLogs()) {
            if (p.getProductionLine() != null && p.getDepartment() != null) {
                map.putIfAbsent(p.getProductionLine(), p.getDepartment());
            }
        }
        return map;
    }

    public List<EnrichedMachine> machinesEnriched(FactoryData data, LocalDate ref) {
        Map<String, String> lineDept = lineToDepartment(data);
        List<EnrichedMachine> list = new ArrayList<>();
        for (MachineStatusEntity m : data.getMachineStatus()) {
            long daysSince = m.getLastMaintenanceDate() != null
                    ? ChronoUnit.DAYS.between(m.getLastMaintenanceDate(), ref)
                    : 0L;
            int interval = m.getMaintenanceIntervalDays() != null ? m.getMaintenanceIntervalDays() : 60;
            long overdue = Math.max(0L, daysSince - interval);
            String dept = m.getDepartment() != null ? m.getDepartment() : lineDept.get(m.getProductionLine());
            list.add(new EnrichedMachine(m, dept, daysSince, interval, overdue));
        }
        return list;
    }

    public List<Map<String, Object>> relationships(FactoryData data) {
        List<String[]> checks = List.of(
                new String[]{"production_logs", "production_line", "machine_status", "production_line"},
                new String[]{"machine_status", "machine_id", "maintenance_records", "machine_id"},
                new String[]{"material_supplier", "material_id", "inventory", "material_id"},
                new String[]{"production_logs", "production_line", "quality_inspection", "production_line"},
                new String[]{"production_logs", "department", "workforce_shifts", "department"},
                new String[]{"production_logs", "vehicle_model", "production_orders", "product"},
                new String[]{"inventory", "material_id", "production_orders", "key_material_id"}
        );
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] c : checks) {
            String a = c[0], ca = c[1], b = c[2], cb = c[3];
            Set<String> src = extractValues(data, a, ca);
            Set<String> vals = extractValues(data, b, cb);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("from", a);
            item.put("to", b);
            item.put("key", ca + " -> " + cb);
            if (!data.has(a) || !data.has(b) || src.isEmpty() || vals.isEmpty()) {
                item.put("status", "unavailable");
                item.put("match_rate", null);
            } else {
                long matches = vals.stream().filter(src::contains).count();
                double rate = (double) matches / vals.size();
                item.put("status", rate > 0.9 ? "linked" : rate > 0 ? "partial" : "no_match");
                item.put("match_rate", Math.round(rate * 1000.0) / 1000.0);
            }
            out.add(item);
        }
        return out;
    }

    private Set<String> extractValues(FactoryData data, String dataset, String col) {
        Set<String> set = new HashSet<>();
        switch (dataset) {
            case "production_logs" -> {
                for (var r : data.getProductionLogs()) {
                    String v = switch (col) {
                        case "production_line" -> r.getProductionLine();
                        case "department" -> r.getDepartment();
                        case "vehicle_model" -> r.getVehicleModel();
                        default -> null;
                    };
                    if (v != null && !v.isBlank()) set.add(v);
                }
            }
            case "machine_status" -> {
                for (var r : data.getMachineStatus()) {
                    String v = switch (col) {
                        case "production_line" -> r.getProductionLine();
                        case "machine_id" -> r.getMachineId();
                        default -> null;
                    };
                    if (v != null && !v.isBlank()) set.add(v);
                }
            }
            case "maintenance_records" -> {
                for (var r : data.getMaintenanceRecords()) {
                    if ("machine_id".equals(col) && r.getMachineId() != null) set.add(r.getMachineId());
                }
            }
            case "material_supplier" -> {
                for (var r : data.getMaterialSupplier()) {
                    if ("material_id".equals(col) && r.getMaterialId() != null) set.add(r.getMaterialId());
                }
            }
            case "inventory" -> {
                for (var r : data.getInventory()) {
                    if ("material_id".equals(col) && r.getMaterialId() != null) set.add(r.getMaterialId());
                }
            }
            case "quality_inspection" -> {
                for (var r : data.getQualityInspection()) {
                    if ("production_line".equals(col) && r.getProductionLine() != null) set.add(r.getProductionLine());
                }
            }
            case "workforce_shifts" -> {
                for (var r : data.getWorkforceShifts()) {
                    if ("department".equals(col) && r.getDepartment() != null) set.add(r.getDepartment());
                }
            }
            case "production_orders" -> {
                for (var r : data.getProductionOrders()) {
                    String v = switch (col) {
                        case "product" -> r.getProduct();
                        case "key_material_id" -> r.getKeyMaterialId();
                        default -> null;
                    };
                    if (v != null && !v.isBlank()) set.add(v);
                }
            }
        }
        return set;
    }

    public double safeDiv(double a, double b) {
        return b == 0.0 ? 0.0 : a / b;
    }
}
