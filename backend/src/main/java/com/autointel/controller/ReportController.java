package com.autointel.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.exception.ApiException;
import com.autointel.model.AlertActionEntity;
import com.autointel.repository.AlertActionRepository;
import com.autointel.repository.AlertRepository;
import com.autointel.service.AlertService;
import com.autointel.service.DataLoaderService;
import com.autointel.service.PipelineService;
import com.autointel.service.ReportService;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private static final String NOTE = "Production logs come from the uploaded file. Machine, maintenance, supplier, inventory, quality, workforce and order data are synthetic until real files are uploaded.";

    private final PipelineService pipeline;
    private final ReportService reportService;
    private final AlertRepository alertRepo;
    private final AlertActionRepository actionRepo;
    private final AlertService alertService;
    private final DataLoaderService dataLoader;

    public ReportController(
            PipelineService pipeline,
            ReportService reportService,
            AlertRepository alertRepo,
            AlertActionRepository actionRepo,
            AlertService alertService,
            DataLoaderService dataLoader) {
        this.pipeline = pipeline;
        this.reportService = reportService;
        this.alertRepo = alertRepo;
        this.actionRepo = actionRepo;
        this.alertService = alertService;
        this.dataLoader = dataLoader;
    }

    private List<Map<String, Object>> alertsAll() {
        return alertRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(a -> alertService.serialize(a, false))
                .toList();
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        pipeline.ensureReady();
        List<Map<String, Object>> alerts = alertsAll();
        Map<String, Map<String, Object>> byDept = new LinkedHashMap<>();
        for (Map<String, Object> a : alerts) {
            String dept = a.get("assigned_department") != null ? String.valueOf(a.get("assigned_department"))
                    : (a.get("department") != null ? String.valueOf(a.get("department")) : "Unassigned");
            Map<String, Object> d = byDept.computeIfAbsent(dept, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("department", k);
                m.put("total", 0);
                m.put("resolved", 0);
                m.put("open", 0);
                return m;
            });
            d.put("total", ((Number) d.get("total")).intValue() + 1);
            String key = "Resolved".equals(a.get("status")) ? "resolved" : "open";
            d.put(key, ((Number) d.get(key)).intValue() + 1);
        }

        List<AlertActionEntity> recentActions = actionRepo.findTop25ByOrderByIdDesc();
        boolean synthetic = dataLoader.getData().getReports().values().stream()
                .anyMatch(r -> Boolean.TRUE.equals(r.get("synthetic")));

        List<Map<String, Object>> disruptions = reportService.historicalDisruptions();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("note", synthetic ? NOTE : null);
        out.put("disruptions", disruptions.stream().limit(200).toList());
        out.put("disruption_count", disruptions.size());
        out.put("production", reportService.productionPerformance());
        out.put("departments", reportService.departmentPerformance());
        out.put("downtime", reportService.downtimeHistory());
        out.put("trends", reportService.riskTrends());
        out.put("resolved_alerts", alerts.stream().filter(a -> "Resolved".equals(a.get("status"))).toList());
        out.put("alert_department_performance", new ArrayList<>(byDept.values()));
        out.put("recent_actions", recentActions.stream().map(x -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("alert_id", x.getAlert().getId());
            m.put("action", x.getAction());
            m.put("to_status", x.getToStatus());
            m.put("note", x.getNote());
            m.put("user_name", x.getUserName());
            m.put("created_at", x.getCreatedAt());
            return m;
        }).toList());
        return out;
    }

    @GetMapping("/download/{name}.csv")
    public ResponseEntity<byte[]> downloadCsv(@PathVariable String name) throws IOException {
        List<Map<String, Object>> rows;
        switch (name) {
            case "disruptions" -> rows = reportService.historicalDisruptions();
            case "production" -> rows = reportService.productionPerformance();
            case "departments" -> rows = reportService.departmentPerformance();
            case "downtime" -> rows = reportService.downtimeHistory();
            case "trends" -> rows = reportService.riskTrends();
            case "alerts", "resolved_alerts" -> {
                pipeline.ensureReady();
                rows = reportService.alertsFrame(alertsAll(), "resolved_alerts".equals(name));
            }
            default -> throw new ApiException(HttpStatus.NOT_FOUND, "Unknown report.");
        }
        String stamp = DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.now());
        byte[] bytes = reportService.toCsvBytes(rows);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"autointel_" + name + "_" + stamp + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=utf-8"))
                .body(bytes);
    }

    @GetMapping("/download/report.pdf")
    public ResponseEntity<byte[]> downloadPdf() {
        pipeline.ensureReady();
        List<Map.Entry<String, List<Map<String, Object>>>> sections = List.of(
                Map.entry("Historical disruptions", reportService.historicalDisruptions()),
                Map.entry("Weekly production performance", reportService.productionPerformance()),
                Map.entry("Department performance", reportService.departmentPerformance()),
                Map.entry("Machine downtime history (monthly)", reportService.downtimeHistory()),
                Map.entry("Daily risk signals", reportService.riskTrends()),
                Map.entry("Alerts", reportService.alertsFrame(alertsAll(), false))
        );
        boolean synthetic = dataLoader.getData().getReports().values().stream()
                .anyMatch(r -> Boolean.TRUE.equals(r.get("synthetic")));
        byte[] pdf = reportService.toPdfBytes("Factory disruption report", sections, synthetic ? List.of(NOTE) : List.of());
        String stamp = DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.now());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"autointel_report_" + stamp + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
