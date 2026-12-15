package com.autointel.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

import com.autointel.model.ProcessingRunEntity;
import com.autointel.model.SettingEntity;
import com.autointel.repository.ProcessingRunRepository;
import com.autointel.repository.SettingRepository;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@Service
public class PipelineService implements ApplicationRunner {

    private final DataLoaderService dataLoader;
    private final RiskDetectionService riskDetection;
    private final AlertService alertService;
    private final ProcessingRunRepository runRepo;
    private final SettingRepository settingRepo;

    public PipelineService(
            DataLoaderService dataLoader,
            RiskDetectionService riskDetection,
            AlertService alertService,
            ProcessingRunRepository runRepo,
            SettingRepository settingRepo) {
        this.dataLoader = dataLoader;
        this.riskDetection = riskDetection;
        this.alertService = alertService;
        this.runRepo = runRepo;
        this.settingRepo = settingRepo;
    }

    @Override
    public void run(ApplicationArguments args) {
        refresh();
    }

    public Map<String, Object> refresh() {
        long t0 = System.nanoTime();
        ProcessingRunEntity run = new ProcessingRunEntity();
        try {
            dataLoader.loadAll();
            AnalysisResult analysis = riskDetection.runAnalysis(true);
            Map<String, Integer> sync = alertService.syncAlerts(analysis.risks);
            double dur = Math.round(((System.nanoTime() - t0) / 1e9) * 100.0) / 100.0;
            run.setStatus("success");
            run.setRisksFound(analysis.risks.size());
            run.setDurationSeconds(dur);
            run.setMessage(analysis.risks.size() + " risks detected, " + sync.get("created") + " new alerts");
        } catch (Exception ex) {
            double dur = Math.round(((System.nanoTime() - t0) / 1e9) * 100.0) / 100.0;
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            run.setStatus("failed");
            run.setMessage(msg.length() > 500 ? msg.substring(0, 500) : msg);
            run.setDurationSeconds(dur);
        }
        runRepo.save(run);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", run.getStatus());
        out.put("message", run.getMessage());
        out.put("duration_seconds", run.getDurationSeconds());
        out.put("created_at", run.getCreatedAt());
        return out;
    }

    public AnalysisResult ensureReady() {
        boolean first = dataLoader.getData().getLoadedAt() == null || !riskDetection.hasCache();
        AnalysisResult analysis = riskDetection.runAnalysis(false);
        if (first) {
            alertService.syncAlerts(analysis.risks);
        }
        return analysis;
    }

    public Map<String, Object> getAssumptions() {
        Map<String, Object> merged = new LinkedHashMap<>(ImpactAnalysisService.DEFAULT_ASSUMPTIONS);
        settingRepo.findById("impact_assumptions").ifPresent(s -> merged.putAll(s.getValue()));
        return merged;
    }

    public Map<String, Object> setAssumptions(Map<String, Object> values) {
        Map<String, Object> merged = getAssumptions();
        if (values != null) merged.putAll(values);
        SettingEntity entity = settingRepo.findById("impact_assumptions").orElseGet(() -> {
            SettingEntity s = new SettingEntity();
            s.setKey("impact_assumptions");
            return s;
        });
        entity.setValue(merged);
        settingRepo.save(entity);
        return merged;
    }

    public Map<String, Object> lastRun() {
        return runRepo.findFirstByOrderByIdDesc().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", r.getStatus());
            m.put("message", r.getMessage());
            m.put("duration_seconds", r.getDurationSeconds());
            m.put("created_at", r.getCreatedAt());
            return m;
        }).orElse(null);
    }
}
