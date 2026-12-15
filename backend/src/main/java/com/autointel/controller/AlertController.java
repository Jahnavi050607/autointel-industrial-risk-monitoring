package com.autointel.controller;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.exception.ApiException;
import com.autointel.model.AlertEntity;
import com.autointel.model.UserEntity;
import com.autointel.repository.AlertRepository;
import com.autointel.service.AlertService;
import com.autointel.service.AuthService;
import com.autointel.service.PipelineService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    public record OptionalNoteRequest(@Size(max = 2000) String note) {}
    public record AssignRequest(@NotBlank @Size(min = 2, max = 80) String department, @Size(max = 2000) String note) {}
    public record NoteRequest(@NotBlank @Size(min = 1, max = 2000) String note) {}
    public record StatusRequest(@NotBlank String status, @Size(max = 2000) String note) {}

    private final AlertRepository alertRepo;
    private final AlertService alertService;
    private final PipelineService pipeline;
    private final AuthService authService;

    public AlertController(AlertRepository alertRepo, AlertService alertService, PipelineService pipeline, AuthService authService) {
        this.alertRepo = alertRepo;
        this.alertService = alertService;
        this.pipeline = pipeline;
        this.authService = authService;
    }

    private AlertEntity getAlert(Long id) {
        return alertRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Alert not found."));
    }

    @GetMapping
    public Map<String, Object> listAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String category) {
        authService.currentUser();
        pipeline.ensureReady();

        List<AlertEntity> all = alertRepo.findAll();
        List<AlertEntity> filtered = all.stream()
                .filter(a -> {
                    if ("active".equals(status)) return !"Resolved".equals(a.getStatus());
                    if (status != null && !status.isBlank()) return status.equals(a.getStatus());
                    return true;
                })
                .filter(a -> severity == null || severity.isBlank() || severity.equals(a.getSeverity()))
                .filter(a -> category == null || category.isBlank() || category.equals(a.getCategory()))
                .sorted(Comparator.<AlertEntity, Boolean>comparing(a -> "high".equals(a.getSeverity())).reversed()
                        .thenComparing(Comparator.comparingDouble(AlertEntity::getRiskScore).reversed()))
                .toList();

        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : alertRepo.countByStatus()) {
            counts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("alerts", filtered.stream().map(a -> alertService.serialize(a, false)).toList());
        out.put("counts", counts);
        out.put("statuses", AlertService.STATUSES);
        return out;
    }

    @GetMapping("/{alertId}")
    @Transactional(readOnly = true)
    public Map<String, Object> alertDetail(@PathVariable Long alertId) {
        authService.currentUser();
        return alertService.serialize(getAlert(alertId), true);
    }

    @PostMapping("/{alertId}/acknowledge")
    @Transactional
    public Map<String, Object> acknowledge(@PathVariable Long alertId, @RequestBody(required = false) OptionalNoteRequest body) {
        UserEntity user = authService.requireRole("operator");
        String note = body != null ? body.note() : null;
        return alertService.serialize(alertService.act(getAlert(alertId), "acknowledge", user.getFullName(), note, null, null), true);
    }

    @PostMapping("/{alertId}/assign")
    @Transactional
    public Map<String, Object> assign(@PathVariable Long alertId, @Valid @RequestBody AssignRequest body) {
        UserEntity user = authService.requireRole("manager");
        return alertService.serialize(alertService.act(getAlert(alertId), "assign", user.getFullName(), body.note(), body.department(), null), true);
    }

    @PostMapping("/{alertId}/notes")
    @Transactional
    public Map<String, Object> addNote(@PathVariable Long alertId, @Valid @RequestBody NoteRequest body) {
        UserEntity user = authService.requireRole("operator");
        return alertService.serialize(alertService.act(getAlert(alertId), "note", user.getFullName(), body.note(), null, null), true);
    }

    @PostMapping("/{alertId}/escalate")
    @Transactional
    public Map<String, Object> escalate(@PathVariable Long alertId, @RequestBody(required = false) OptionalNoteRequest body) {
        UserEntity user = authService.requireRole("manager");
        String note = body != null ? body.note() : null;
        return alertService.serialize(alertService.act(getAlert(alertId), "escalate", user.getFullName(), note, null, null), true);
    }

    @PostMapping("/{alertId}/status")
    @Transactional
    public Map<String, Object> setStatus(@PathVariable Long alertId, @Valid @RequestBody StatusRequest body) {
        UserEntity user = authService.requireRole("operator");
        if (!AlertService.STATUSES.contains(body.status())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Status must be one of " + AlertService.STATUSES + ".");
        }
        if (List.of("Resolved", "Escalated", "Assigned").contains(body.status())
                && List.of("viewer", "operator").contains(user.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Setting '" + body.status() + "' needs the manager role.");
        }
        return alertService.serialize(alertService.act(getAlert(alertId), "status", user.getFullName(), body.note(), null, body.status()), true);
    }

    @PostMapping("/{alertId}/resolve")
    @Transactional
    public Map<String, Object> resolve(@PathVariable Long alertId, @RequestBody(required = false) OptionalNoteRequest body) {
        UserEntity user = authService.requireRole("manager");
        String note = body != null ? body.note() : null;
        return alertService.serialize(alertService.act(getAlert(alertId), "resolve", user.getFullName(), note, null, null), true);
    }

    @PostMapping("/{alertId}/reopen")
    @Transactional
    public Map<String, Object> reopen(@PathVariable Long alertId, @RequestBody(required = false) OptionalNoteRequest body) {
        UserEntity user = authService.requireRole("manager");
        String note = body != null ? body.note() : null;
        return alertService.serialize(alertService.act(getAlert(alertId), "reopen", user.getFullName(), note, null, null), true);
    }
}
