package com.autointel.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.autointel.model.AlertActionEntity;
import com.autointel.model.AlertEntity;
import com.autointel.repository.AlertRepository;

@Service
public class AlertService {

    public static final List<String> STATUSES = List.of(
            "Open", "Acknowledged", "Assigned", "In Progress", "Escalated", "Resolved"
    );

    private final AlertRepository alertRepo;

    public AlertService(AlertRepository alertRepo) {
        this.alertRepo = alertRepo;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Integer> syncAlerts(List<Map<String, Object>> risks) {
        Map<String, AlertEntity> existing = new HashMap<>();
        for (AlertEntity a : alertRepo.findAll()) {
            existing.put(a.getRiskKey(), a);
        }

        Set<String> seen = new HashSet<>();
        int created = 0;

        for (Map<String, Object> r : risks) {
            if ("low".equals(r.get("severity"))) continue;
            String key = String.valueOf(r.get("key"));
            seen.add(key);

            AlertEntity a = existing.get(key);
            if (a == null) {
                a = new AlertEntity();
                a.setRiskKey(key);
                a.setCategory(String.valueOf(r.get("category")));
                a.setTitle(String.valueOf(r.get("title")));
                a.setSeverity(String.valueOf(r.get("severity")));
                a.setRiskScore(((Number) r.get("score")).doubleValue());
                a.setDepartment((String) r.get("department"));
                a.setReason(String.valueOf(r.get("reason")));
                a.setAffected((List<String>) r.get("affected"));
                a.setStatus("Open");

                AlertActionEntity action = new AlertActionEntity();
                action.setAlert(a);
                action.setAction("created");
                action.setToStatus("Open");
                action.setNote("Detected by AUTOINTEL");
                action.setUserName("System");
                a.getActions().add(action);
                alertRepo.save(a);
                created++;
            } else {
                a.setSeverity(String.valueOf(r.get("severity")));
                a.setRiskScore(((Number) r.get("score")).doubleValue());
                a.setReason(String.valueOf(r.get("reason")));
                a.setTitle(String.valueOf(r.get("title")));
                a.setStillDetected(true);
                alertRepo.save(a);
            }
        }

        for (var entry : existing.entrySet()) {
            if (!seen.contains(entry.getKey())) {
                AlertEntity a = entry.getValue();
                if (a.isStillDetected()) {
                    a.setStillDetected(false);
                    alertRepo.save(a);
                }
            }
        }
        return Map.of("created", created, "active", seen.size());
    }

    @Transactional
    public AlertEntity act(AlertEntity alert, String action, String userName, String note, String department, String status) {
        String before = alert.getStatus();
        switch (action) {
            case "acknowledge" -> {
                if ("Open".equals(alert.getStatus())) alert.setStatus("Acknowledged");
            }
            case "assign" -> {
                alert.setAssignedDepartment(department);
                if ("Open".equals(alert.getStatus()) || "Acknowledged".equals(alert.getStatus())) {
                    alert.setStatus("Assigned");
                }
            }
            case "escalate" -> {
                alert.setEscalated(true);
                alert.setStatus("Escalated");
            }
            case "status" -> alert.setStatus(status);
            case "resolve" -> alert.setStatus("Resolved");
            case "reopen" -> {
                alert.setStatus("Open");
                alert.setResolvedAt(null);
            }
            default -> {}
        }

        if ("Resolved".equals(alert.getStatus()) && !"Resolved".equals(before)) {
            alert.setResolvedAt(Instant.now());
        }
        alert.setUpdatedAt(Instant.now());

        AlertActionEntity act = new AlertActionEntity();
        act.setAlert(alert);
        act.setAction(action);
        act.setFromStatus(before);
        act.setToStatus(alert.getStatus());
        act.setDepartment(department);
        act.setNote(note);
        act.setUserName(userName);
        alert.getActions().add(act);

        return alertRepo.save(alert);
    }

    public Map<String, Object> serialize(AlertEntity a, boolean withActions) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("id", a.getId());
        d.put("risk_key", a.getRiskKey());
        d.put("category", a.getCategory());
        d.put("title", a.getTitle());
        d.put("severity", a.getSeverity());
        d.put("risk_score", a.getRiskScore());
        d.put("department", a.getDepartment());
        d.put("reason", a.getReason());
        d.put("affected", a.getAffected());
        d.put("status", a.getStatus());
        d.put("assigned_department", a.getAssignedDepartment());
        d.put("escalated", a.isEscalated());
        d.put("still_detected", a.isStillDetected());
        d.put("created_at", a.getCreatedAt());
        d.put("updated_at", a.getUpdatedAt());
        d.put("resolved_at", a.getResolvedAt());
        if (withActions) {
            d.put("actions", a.getActions().stream().map(x -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", x.getId());
                m.put("action", x.getAction());
                m.put("from_status", x.getFromStatus());
                m.put("to_status", x.getToStatus());
                m.put("department", x.getDepartment());
                m.put("note", x.getNote());
                m.put("user_name", x.getUserName());
                m.put("created_at", x.getCreatedAt());
                return m;
            }).toList());
        }
        return d;
    }
}
