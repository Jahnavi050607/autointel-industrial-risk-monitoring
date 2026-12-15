package com.autointel.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.model.AlertEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.repository.AlertRepository;
import com.autointel.service.AlertService;
import com.autointel.service.DashboardKpiService;
import com.autointel.service.DataLoaderService;
import com.autointel.service.DataProcessorService.EnrichedMachine;
import com.autointel.service.FactoryData;
import com.autointel.service.ImpactAnalysisService;
import com.autointel.service.PipelineService;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final PipelineService pipeline;
    private final DataLoaderService dataLoader;
    private final DashboardKpiService kpiService;
    private final ImpactAnalysisService impactService;
    private final AlertRepository alertRepo;
    private final AlertService alertService;

    public DashboardController(
            PipelineService pipeline,
            DataLoaderService dataLoader,
            DashboardKpiService kpiService,
            ImpactAnalysisService impactService,
            AlertRepository alertRepo,
            AlertService alertService) {
        this.pipeline = pipeline;
        this.dataLoader = dataLoader;
        this.kpiService = kpiService;
        this.impactService = impactService;
        this.alertRepo = alertRepo;
        this.alertService = alertService;
    }

    @GetMapping
    @SuppressWarnings("unchecked")
    public Map<String, Object> dashboard() {
        AnalysisResult analysis = pipeline.ensureReady();
        FactoryData data = dataLoader.getData();
        List<ProductionLogEntity> prod = data.getProductionLogs();
        Map<String, Object> assumptions = pipeline.getAssumptions();
        Map<String, Object> impact = impactService.summarize(analysis, assumptions);

        // Production trend (last 30 days)
        Map<LocalDate, long[]> byDate = new TreeMap<>();
        for (ProductionLogEntity p : prod) {
            if (p.getDate() == null) continue;
            long[] agg = byDate.computeIfAbsent(p.getDate(), k -> new long[2]);
            agg[0] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            agg[1] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
        List<Map<String, Object>> trend = new ArrayList<>();
        List<Map.Entry<LocalDate, long[]>> entries = new ArrayList<>(byDate.entrySet());
        int start = Math.max(0, entries.size() - 30);
        for (int i = start; i < entries.size(); i++) {
            var e = entries.get(i);
            long planned = e.getValue()[0], actual = e.getValue()[1];
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", e.getKey().format(fmt));
            item.put("planned", planned);
            item.put("actual", actual);
            item.put("efficiency", planned > 0 ? Math.round((double) actual / planned * 1000.0) / 10.0 : 0.0);
            trend.add(item);
        }

        // Machine health
        Map<String, Integer> healthMap = new LinkedHashMap<>();
        for (EnrichedMachine m : analysis.machines) {
            String st = m.entity.getMachineStatus() != null ? m.entity.getMachineStatus() : "Unknown";
            healthMap.merge(st, 1, Integer::sum);
        }
        List<Map<String, Object>> health = healthMap.entrySet().stream()
                .map(e -> Map.<String, Object>of("status", e.getKey(), "count", e.getValue()))
                .toList();

        // Risk by category
        Map<String, Map<String, Object>> byCat = new LinkedHashMap<>();
        for (Map<String, Object> r : analysis.risks) {
            String catLabel = String.valueOf(r.get("category_label"));
            Map<String, Object> c = byCat.computeIfAbsent(catLabel, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("category", k);
                m.put("high", 0);
                m.put("medium", 0);
                m.put("low", 0);
                return m;
            });
            String sev = String.valueOf(r.get("severity"));
            c.put(sev, ((Number) c.get(sev)).intValue() + 1);
        }

        // Department efficiency
        Map<String, long[]> deptAgg = new TreeMap<>();
        for (ProductionLogEntity p : prod) {
            if (p.getDepartment() == null) continue;
            long[] a = deptAgg.computeIfAbsent(p.getDepartment(), k -> new long[2]);
            a[0] += p.getPlannedUnits() != null ? p.getPlannedUnits() : 0;
            a[1] += p.getActualUnits() != null ? p.getActualUnits() : 0;
        }
        List<Map<String, Object>> dept = new ArrayList<>();
        for (var e : deptAgg.entrySet()) {
            long pl = e.getValue()[0], ac = e.getValue()[1];
            dept.add(Map.of("department", e.getKey(), "efficiency", pl > 0 ? Math.round((double) ac / pl * 1000.0) / 10.0 : 0.0));
        }

        List<AlertEntity> recent = alertRepo.findAllByStatusNotOrderByRiskScoreDescCreatedAtDesc("Resolved")
                .stream().limit(6).toList();

        Map<String, Object> dataSources = new LinkedHashMap<>();
        data.getReports().forEach((k, r) -> {
            Map<String, Object> src = new LinkedHashMap<>();
            src.put("rows", r.getOrDefault("rows", 0));
            src.put("synthetic", r.getOrDefault("synthetic", false));
            src.put("file", r.get("file"));
            dataSources.put(k, src);
        });

        Map<String, Object> totals = (Map<String, Object>) impact.get("totals");
        Map<String, Object> impAssump = (Map<String, Object>) impact.get("assumptions");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("reference_date", analysis.referenceDate);
        out.put("kpis", kpiService.kpis(analysis));
        out.put("financial_impact", totals.get("financial_impact"));
        out.put("currency", impAssump.get("currency"));
        out.put("production_trend", trend);
        out.put("machine_health", health);
        out.put("risk_by_category", new ArrayList<>(byCat.values()));
        out.put("department_efficiency", dept);
        out.put("recent_alerts", recent.stream().map(a -> alertService.serialize(a, false)).toList());
        out.put("data_sources", dataSources);
        return out;
    }
}
