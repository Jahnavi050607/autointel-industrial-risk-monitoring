package com.autointel.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.autointel.model.ProductionLogEntity;
import com.autointel.service.DataProcessorService.EnrichedMachine;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@Service
public class DashboardKpiService {

    private final DataLoaderService dataLoader;

    public DashboardKpiService(DataLoaderService dataLoader) {
        this.dataLoader = dataLoader;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> kpis(AnalysisResult analysis) {
        FactoryData data = dataLoader.getData();
        List<ProductionLogEntity> prod = data.getProductionLogs();
        List<EnrichedMachine> machines = analysis.machines;
        LocalDate ref = LocalDate.parse(analysis.referenceDate);
        LocalDate weekCut = ref.minusDays(7);

        List<ProductionLogEntity> week = prod.stream()
                .filter(p -> p.getDate() != null && p.getDate().isAfter(weekCut))
                .toList();

        long totalActual = prod.stream().mapToLong(p -> p.getActualUnits() != null ? p.getActualUnits() : 0).sum();
        long totalPlanned = prod.stream().mapToLong(p -> p.getPlannedUnits() != null ? p.getPlannedUnits() : 0).sum();
        long weekActual = week.stream().mapToLong(p -> p.getActualUnits() != null ? p.getActualUnits() : 0).sum();
        long weekPlanned = week.stream().mapToLong(p -> p.getPlannedUnits() != null ? p.getPlannedUnits() : 0).sum();

        LocalDate minDate = prod.stream().map(ProductionLogEntity::getDate).filter(d -> d != null).min(LocalDate::compareTo).orElse(null);
        LocalDate maxDate = prod.stream().map(ProductionLogEntity::getDate).filter(d -> d != null).max(LocalDate::compareTo).orElse(null);
        String period = null;
        if (minDate != null && maxDate != null) {
            var fmt = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", java.util.Locale.ENGLISH);
            period = minDate.format(fmt) + " to " + maxDate.format(fmt);
        }

        long activeMachines = machines.stream()
                .filter(m -> "running".equalsIgnoreCase(m.entity.getMachineStatus()))
                .count();

        Set<String> machinesAtRisk = new HashSet<>();
        long highRiskAlerts = 0;
        long ordersAtRisk = 0;
        for (Map<String, Object> r : analysis.risks) {
            if ("machine".equals(r.get("category")) && !"low".equals(r.get("severity"))) {
                List<String> aff = (List<String>) r.get("affected");
                if (aff != null && !aff.isEmpty()) machinesAtRisk.add(aff.get(0));
            }
            if ("high".equals(r.get("severity"))) highRiskAlerts++;
            if (String.valueOf(r.get("key")).startsWith("demand:order:")) ordersAtRisk++;
        }

        Map<String, Object> k = new LinkedHashMap<>();
        k.put("total_production", prod.isEmpty() ? null : totalActual);
        k.put("production_period", period);
        k.put("last_7_days_production", week.isEmpty() ? null : weekActual);
        k.put("efficiency", prod.isEmpty() || totalPlanned == 0 ? null : round1((double) totalActual / totalPlanned * 100.0));
        k.put("last_7_days_efficiency", week.isEmpty() || weekPlanned == 0 ? null : round1((double) weekActual / weekPlanned * 100.0));
        k.put("active_machines", machines.isEmpty() ? null : activeMachines);
        k.put("total_machines", machines.isEmpty() ? null : machines.size());
        k.put("machines_at_risk", machinesAtRisk.size());
        k.put("high_risk_alerts", highRiskAlerts);
        k.put("orders_at_risk", ordersAtRisk);
        return k;
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
