package com.autointel.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.exception.ApiException;
import com.autointel.service.AuthService;
import com.autointel.service.ImpactAnalysisService;
import com.autointel.service.PipelineService;
import com.autointel.service.RiskDetectionService;
import com.autointel.service.RiskDetectionService.AnalysisResult;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

@RestController
@RequestMapping("/api")
public class RiskController {

    public record AssumptionsRequest(
            @DecimalMin(value = "0.01") @DecimalMax("24.0") Double shift_hours,
            @DecimalMin("0.0") Double margin_per_vehicle,
            @DecimalMin("0.0") Double downtime_cost_per_hour,
            @DecimalMin("0.0") Double rework_cost_per_unit,
            @DecimalMin("0.0") Double late_penalty_per_unit_day,
            @DecimalMin("0.0") @DecimalMax("60.0") Double default_supplier_delay_days,
            String currency
    ) {}

    private final PipelineService pipeline;
    private final ImpactAnalysisService impactService;
    private final AuthService authService;

    public RiskController(PipelineService pipeline, ImpactAnalysisService impactService, AuthService authService) {
        this.pipeline = pipeline;
        this.impactService = impactService;
        this.authService = authService;
    }

    @GetMapping("/risks")
    public Map<String, Object> risks(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String department) {
        AnalysisResult a = pipeline.ensureReady();
        List<Map<String, Object>> items = a.risks;
        if (category != null && !category.isBlank()) {
            items = items.stream().filter(r -> category.equals(r.get("category"))).toList();
        }
        if (severity != null && !severity.isBlank()) {
            items = items.stream().filter(r -> severity.equals(r.get("severity"))).toList();
        }
        if (department != null && !department.isBlank()) {
            items = items.stream().filter(r -> department.equals(r.get("department"))).toList();
        }

        Map<String, Map<String, Object>> counts = new LinkedHashMap<>();
        RiskDetectionService.CATEGORIES.forEach((c, label) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", label);
            m.put("high", 0);
            m.put("medium", 0);
            m.put("low", 0);
            counts.put(c, m);
        });
        for (Map<String, Object> r : a.risks) {
            Map<String, Object> c = counts.get(String.valueOf(r.get("category")));
            if (c != null) {
                String sev = String.valueOf(r.get("severity"));
                c.put(sev, ((Number) c.get(sev)).intValue() + 1);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("reference_date", a.referenceDate);
        out.put("total", a.risks.size());
        out.put("risks", items);
        out.put("counts", counts);
        out.put("models", a.models);
        out.put("categories", RiskDetectionService.CATEGORIES);
        return out;
    }

    @GetMapping("/risks/models")
    public Map<String, Object> models() {
        return pipeline.ensureReady().models;
    }

    @GetMapping("/risks/detail")
    public Map<String, Object> riskDetail(@RequestParam String key) {
        AnalysisResult a = pipeline.ensureReady();
        Map<String, Object> r = a.risks.stream()
                .filter(x -> key.equals(x.get("key")))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Risk not found. It may no longer be detected after the last data refresh."));
        Map<String, Object> out = new LinkedHashMap<>(r);
        out.put("impact", impactService.riskImpact(r, a, pipeline.getAssumptions()));
        return out;
    }

    @GetMapping("/impact")
    public Map<String, Object> impact() {
        return impactService.summarize(pipeline.ensureReady(), pipeline.getAssumptions());
    }

    @PutMapping("/impact/assumptions")
    public Map<String, Object> updateAssumptions(@Valid @RequestBody AssumptionsRequest body) {
        authService.requireRole("manager");
        Map<String, Object> patch = new LinkedHashMap<>();
        if (body.shift_hours() != null) patch.put("shift_hours", body.shift_hours());
        if (body.margin_per_vehicle() != null) patch.put("margin_per_vehicle", body.margin_per_vehicle());
        if (body.downtime_cost_per_hour() != null) patch.put("downtime_cost_per_hour", body.downtime_cost_per_hour());
        if (body.rework_cost_per_unit() != null) patch.put("rework_cost_per_unit", body.rework_cost_per_unit());
        if (body.late_penalty_per_unit_day() != null) patch.put("late_penalty_per_unit_day", body.late_penalty_per_unit_day());
        if (body.default_supplier_delay_days() != null) patch.put("default_supplier_delay_days", body.default_supplier_delay_days());
        if (body.currency() != null) patch.put("currency", body.currency());
        return pipeline.setAssumptions(patch);
    }
}
