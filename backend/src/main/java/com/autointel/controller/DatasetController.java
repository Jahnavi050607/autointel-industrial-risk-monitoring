package com.autointel.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.autointel.exception.ApiException;
import com.autointel.model.DatasetUploadEntity;
import com.autointel.model.UserEntity;
import com.autointel.repository.DatasetUploadRepository;
import com.autointel.repository.ProcessingRunRepository;
import com.autointel.service.AuthService;
import com.autointel.service.DataLoaderService;
import com.autointel.service.DataProcessorService;
import com.autointel.service.DataValidationService;
import com.autointel.service.DataValidationService.DatasetSchema;
import com.autointel.service.DataValidationService.DetectionResult;
import com.autointel.service.DataValidationService.ParsedCsv;
import com.autointel.service.FactoryData;
import com.autointel.service.PipelineService;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private static final long MAX_BYTES = 20L * 1024 * 1024;

    private final DataLoaderService dataLoader;
    private final DataValidationService validation;
    private final DataProcessorService processor;
    private final PipelineService pipeline;
    private final DatasetUploadRepository uploadRepo;
    private final ProcessingRunRepository runRepo;
    private final AuthService authService;

    public DatasetController(
            DataLoaderService dataLoader,
            DataValidationService validation,
            DataProcessorService processor,
            PipelineService pipeline,
            DatasetUploadRepository uploadRepo,
            ProcessingRunRepository runRepo,
            AuthService authService) {
        this.dataLoader = dataLoader;
        this.validation = validation;
        this.processor = processor;
        this.pipeline = pipeline;
        this.uploadRepo = uploadRepo;
        this.runRepo = runRepo;
        this.authService = authService;
    }

    @GetMapping
    public Map<String, Object> datasets() {
        authService.currentUser();
        FactoryData data = dataLoader.getData();
        List<Map<String, Object>> out = new ArrayList<>();
        for (var entry : DataValidationService.SCHEMAS.entrySet()) {
            String key = entry.getKey();
            DatasetSchema schema = entry.getValue();
            Map<String, Object> r = data.getReports().getOrDefault(key, Map.of());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", key);
            item.put("label", schema.label());
            item.put("expected_file", schema.filename());
            item.put("file", r.get("file"));
            item.put("rows", r.getOrDefault("rows", 0));
            item.put("valid", r.getOrDefault("valid", false));
            item.put("synthetic", r.getOrDefault("synthetic", false));
            item.put("missing_file", r.getOrDefault("missing_file", false));
            item.put("errors", r.getOrDefault("errors", List.of()));
            item.put("warnings", r.getOrDefault("warnings", List.of()));
            item.put("column_report", r.getOrDefault("column_report", List.of()));
            item.put("duplicate_rows", r.getOrDefault("duplicate_rows", 0));
            item.put("missing_values", r.getOrDefault("missing_values", 0));
            item.put("modified_at", r.get("modified_at"));
            item.put("required_columns", new ArrayList<>(schema.required().keySet()));
            item.put("optional_columns", new ArrayList<>(schema.optional().keySet()));
            out.add(item);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("datasets", out);
        res.put("relationships", processor.relationships(data));
        res.put("unmatched_files", data.getUnmatched());
        res.put("loaded_at", data.getLoadedAt());
        res.put("last_run", pipeline.lastRun());
        return res;
    }

    @GetMapping("/{key}/preview")
    public Map<String, Object> preview(@PathVariable String key, @RequestParam(defaultValue = "25") int rows) {
        authService.currentUser();
        if (!DataValidationService.SCHEMAS.containsKey(key)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Unknown dataset.");
        }
        FactoryData data = dataLoader.getData();
        String file = data.getFiles().get(key);
        if (file == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No file loaded for this dataset.");
        }
        try {
            ParsedCsv csv = validation.readCsv(dataLoader.getDataDir().resolve(file));
            int limit = Math.min(Math.max(rows, 1), 200);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("key", key);
            out.put("file", file);
            out.put("rows", csv.rows().size());
            out.put("columns", csv.columns());
            out.put("records", validation.preview(csv, limit));
            return out;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not read dataset file: " + ex.getMessage());
        }
    }

    @PostMapping("/upload")
    @SuppressWarnings("unchecked")
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "dataset", required = false) String dataset) {
        UserEntity user = authService.requireRole("manager");
        String original = file.getOriginalFilename();
        if (original == null || !original.toLowerCase().endsWith(".csv")) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Please upload a .csv file.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File is larger than 20 MB.");
        }

        String safe = original.replaceAll("[^A-Za-z0-9_.-]", "_");
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
        Path stored = dataLoader.getUploadDir().resolve(stamp + "_" + safe);

        ParsedCsv csv;
        try {
            Files.createDirectories(dataLoader.getUploadDir());
            Files.write(stored, file.getBytes());
            csv = validation.readCsv(stored);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Could not read the CSV: " + ex.getMessage());
        }

        String key;
        double score;
        if (dataset != null && DataValidationService.SCHEMAS.containsKey(dataset)) {
            key = dataset;
            score = 1.0;
        } else {
            DetectionResult det = validation.detectDataset(csv.columns(), original);
            key = det.key();
            score = det.score();
        }

        if (key == null) {
            DatasetUploadEntity rec = new DatasetUploadEntity();
            rec.setOriginalFilename(original);
            rec.setStoredFilename(stored.getFileName().toString());
            rec.setRows(csv.rows().size());
            rec.setColumns(csv.columns());
            rec.setStatus("rejected");
            rec.setErrors(1);
            rec.setReport(Map.of("message", "Columns do not match any known dataset."));
            rec.setUploadedBy(user.getFullName());
            uploadRepo.save(rec);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Could not tell which dataset this is (best column match " + (int) (score * 100) + "%). Choose the dataset type and check the column names.");
        }

        Map<String, Object> report = validation.validate(csv, key);
        boolean valid = Boolean.TRUE.equals(report.get("valid"));
        String status = valid ? "accepted" : "rejected";
        String installed = null;
        if (valid) {
            try {
                installed = dataLoader.installUpload(stored, key);
            } catch (Exception ex) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not install uploaded CSV: " + ex.getMessage());
            }
        }

        List<Object> errs = (List<Object>) report.get("errors");
        List<Object> warns = (List<Object>) report.get("warnings");

        DatasetUploadEntity rec = new DatasetUploadEntity();
        rec.setOriginalFilename(original);
        rec.setStoredFilename(stored.getFileName().toString());
        rec.setDatasetKey(key);
        rec.setRows(((Number) report.get("rows")).intValue());
        rec.setColumns((List<String>) report.get("columns"));
        rec.setStatus(status);
        rec.setErrors(errs.size());
        rec.setWarnings(warns.size());
        rec.setReport(report);
        rec.setUploadedBy(user.getFullName());
        uploadRepo.save(rec);

        Map<String, Object> run = installed != null ? pipeline.refresh() : null;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", status);
        out.put("dataset", key);
        out.put("label", DataValidationService.SCHEMAS.get(key).label());
        out.put("match_score", score);
        out.put("installed_as", installed);
        out.put("report", report);
        out.put("preview", validation.preview(csv, 10));
        out.put("processing", run);
        return out;
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh() {
        authService.requireRole("manager");
        return pipeline.refresh();
    }

    @GetMapping("/uploads/history")
    public List<Map<String, Object>> history() {
        authService.currentUser();
        return uploadRepo.findTop50ByOrderByIdDesc().stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("original_filename", r.getOriginalFilename());
            m.put("dataset_key", r.getDatasetKey());
            m.put("rows", r.getRows());
            m.put("status", r.getStatus());
            m.put("errors", r.getErrors());
            m.put("warnings", r.getWarnings());
            m.put("uploaded_by", r.getUploadedBy());
            m.put("created_at", r.getCreatedAt());
            return m;
        }).toList();
    }

    @GetMapping("/runs/history")
    public List<Map<String, Object>> runs() {
        authService.currentUser();
        return runRepo.findTop20ByOrderByIdDesc().stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("status", r.getStatus());
            m.put("message", r.getMessage());
            m.put("risks_found", r.getRisksFound());
            m.put("duration_seconds", r.getDurationSeconds());
            m.put("created_at", r.getCreatedAt());
            return m;
        }).toList();
    }
}
