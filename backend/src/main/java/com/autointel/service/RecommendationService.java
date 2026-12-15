package com.autointel.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.autointel.config.AppProperties;
import com.autointel.service.OllamaService.OllamaUnavailableException;
import com.autointel.service.RiskDetectionService.AnalysisResult;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class RecommendationService {

    private static final Pattern NUM_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?");

    private static final String SYSTEM_PROMPT = """
            You are AUTOINTEL, an assistant for an automobile manufacturing plant.
            Rules you must follow:
            - Use ONLY the facts in the CONTEXT JSON. Never invent machines, orders, records, risk scores, dates or money amounts.
            - If the context does not contain the answer, say you do not have that data.
            - Copy numbers exactly as they appear in the context. Do not calculate new financial figures.
            - Clearly mark anything that is a general suggestion rather than a fact from the data.
            - Some datasets are synthetic (synthetic_data: true); mention that when it matters.
            - Be concise and practical. Name the responsible department for each action.""";

    private static final Map<String, Map<String, List<String>>> PLAYBOOK = Map.of(
            "machine", Map.of(
                    "causes", List.of("Bearing wear or misalignment (high vibration)", "Cooling or lubrication problem (high temperature)", "Preventive maintenance overdue"),
                    "actions", List.of("Inspect the machine before the next shift", "Check cooling, lubrication and fasteners", "Schedule the overdue preventive maintenance", "Prepare a backup station or reroute work if it fails"),
                    "preventive", List.of("Set temperature and vibration alarms below the failure limits", "Keep maintenance intervals on schedule"),
                    "departments", List.of("Maintenance Team", "Production Supervisor")
            ),
            "material", Map.of(
                    "causes", List.of("Supplier delivering late", "Stock reserved for orders leaves too little free stock", "Minimum stock level too low for current demand"),
                    "actions", List.of("Expedite the pending delivery with the supplier", "Identify an alternate supplier or substitute part", "Re-sequence orders that need this material"),
                    "preventive", List.of("Review safety stock levels", "Track supplier on-time performance monthly"),
                    "departments", List.of("Procurement & Supply Chain", "Warehouse & Inventory", "Production Planning")
            ),
            "quality", Map.of(
                    "causes", List.of("Process drift on the line", "Tooling or fixture wear", "Incoming material quality"),
                    "actions", List.of("Run a root-cause check on the top defect type", "Increase inspection frequency on this line", "Verify tooling and process parameters"),
                    "preventive", List.of("Statistical process control charts on key parameters", "Supplier quality audits"),
                    "departments", List.of("Quality Control", "Production Supervisor")
            ),
            "workforce", Map.of(
                    "causes", List.of("Higher than usual absences", "Shift plan does not cover required skills"),
                    "actions", List.of("Arrange cover from other shifts or departments", "Prioritise skilled stations", "Approve overtime if needed"),
                    "preventive", List.of("Cross-train operators", "Keep a standby pool for critical stations"),
                    "departments", List.of("HR & Workforce", "Production Supervisor")
            ),
            "demand", Map.of(
                    "causes", List.of("Output below plan on the line", "Material or capacity constraints for the order", "Schedule changes or rush orders"),
                    "actions", List.of("Re-sequence production to protect high-priority orders", "Confirm material and capacity for the order", "Inform the customer early if a delay is likely"),
                    "preventive", List.of("Weekly capacity vs demand review", "Buffer time for high-priority orders"),
                    "departments", List.of("Production Planning", "Sales & Customer Delivery")
            )
    );

    private final OllamaService ollamaService;
    private final AppProperties props;
    private final ObjectMapper objectMapper;

    public RecommendationService(OllamaService ollamaService, AppProperties props, ObjectMapper objectMapper) {
        this.ollamaService = ollamaService;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> riskContext(Map<String, Object> risk, Map<String, Object> impact) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : List.of("key", "title", "category_label", "severity", "score", "confidence",
                "reason", "department", "responsible_department", "affected", "method", "detected_at", "evidence", "synthetic_data")) {
            m.put(k, risk.get(k));
        }
        if (impact != null) m.put("impact", impact);
        return m;
    }

    private Set<String> numbersIn(String text) {
        Set<String> nums = new LinkedHashSet<>();
        Matcher matcher = NUM_PATTERN.matcher(text.replace(",", ""));
        while (matcher.find()) {
            nums.add(matcher.group());
        }
        return nums;
    }

    private List<String> unverifiedNumbers(String answer, Object context) {
        try {
            String ctxJson = objectMapper.writeValueAsString(context);
            Set<String> ctxNums = numbersIn(ctxJson);
            List<Double> ctxDoubles = new ArrayList<>();
            for (String c : ctxNums) {
                try {
                    ctxDoubles.add(Double.parseDouble(c));
                } catch (NumberFormatException ignored) {}
            }
            Set<String> bad = new TreeSet<>();
            for (String n : numbersIn(answer)) {
                if (ctxNums.contains(n)) continue;
                double val = Double.parseDouble(n);
                if (val <= 10.0) continue;
                boolean close = ctxDoubles.stream().anyMatch(c -> Math.abs(val - c) < 0.051);
                if (!close) bad.add(n);
            }
            return bad.stream().limit(10).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    public Map<String, Object> fallback(Map<String, Object> risk) {
        String cat = String.valueOf(risk.get("category"));
        Map<String, List<String>> p = PLAYBOOK.getOrDefault(cat, PLAYBOOK.get("demand"));
        String respDept = String.valueOf(risk.get("responsible_department"));
        List<String> depts = new ArrayList<>();
        depts.add(respDept);
        for (String d : p.get("departments")) {
            if (!d.equals(respDept)) depts.add(d);
        }

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("summary", risk.get("title") + ". " + risk.get("reason"));
        content.put("why", "Detected by " + risk.get("method") + " with a risk score of " + risk.get("score") + " (" + risk.get("severity") + ").");
        content.put("causes", p.get("causes"));
        content.put("actions", p.get("actions"));
        content.put("preventive", p.get("preventive"));
        content.put("departments", depts);
        return content;
    }

    public Map<String, Object> recommend(Map<String, Object> risk, Map<String, Object> impact) {
        Map<String, Object> ctx = riskContext(risk, impact);
        try {
            String ctxJson = objectMapper.writeValueAsString(ctx);
            String prompt = "CONTEXT:\n" + ctxJson +
                    "\n\nReturn JSON with keys: summary (2 sentences), why (why it was flagged, using the reason and evidence), " +
                    "causes (list of possible causes, marked as possibilities), actions (list of corrective actions), " +
                    "preventive (list of preventive actions), departments (list of responsible departments).";
            String raw = ollamaService.chat(List.of(
                    Map.of("role", "system", "content", SYSTEM_PROMPT),
                    Map.of("role", "user", "content", prompt)
            ), true);

            Map<String, Object> content = objectMapper.readValue(raw, new TypeReference<>() {});
            for (String k : List.of("causes", "actions", "preventive", "departments")) {
                Object val = content.get(k);
                if (val instanceof List<?> l) {
                    content.put(k, l.stream().map(String::valueOf).toList());
                } else if (val != null) {
                    content.put(k, List.of(String.valueOf(val)));
                } else {
                    content.put(k, List.of());
                }
            }
            content.put("summary", content.get("summary") != null ? String.valueOf(content.get("summary")) : "");
            content.put("why", content.get("why") != null ? String.valueOf(content.get("why")) : "");

            List<String> warnings = unverifiedNumbers(objectMapper.writeValueAsString(content), ctx);
            List<String> msgs = warnings.isEmpty() ? List.of() : List.of(
                    "The AI mentioned numbers not found in the data: " + String.join(", ", warnings) + ". Treat them as unverified."
            );

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("source", "ollama");
            res.put("model", props.getOllama().getModel());
            res.put("content", content);
            res.put("warnings", msgs);
            return res;
        } catch (OllamaUnavailableException ex) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("source", "fallback");
            res.put("model", null);
            res.put("content", fallback(risk));
            res.put("warnings", List.of(ex.getMessage() + " Showing the built-in rule-based recommendation instead."));
            return res;
        } catch (Exception ex) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("source", "fallback");
            res.put("model", null);
            res.put("content", fallback(risk));
            res.put("warnings", List.of("The AI reply was not valid structured output. Showing the rule-based recommendation instead."));
            return res;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> factoryContext(AnalysisResult analysis, Map<String, Object> kpis, Map<String, Object> impactTotals) {
        Map<String, Object> impFlat = new LinkedHashMap<>();
        impactTotals.forEach((k, v) -> {
            if (v instanceof Map<?, ?> m) impFlat.put(k, m.get("value"));
        });
        List<Map<String, Object>> topRisks = analysis.risks.stream().limit(12).map(r -> riskContext(r, null)).toList();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String s : List.of("high", "medium", "low")) {
            counts.put(s, analysis.risks.stream().filter(r -> s.equals(r.get("severity"))).count());
        }
        Map<String, Object> modelsSummary = new LinkedHashMap<>();
        analysis.models.forEach((k, mObj) -> {
            if (mObj instanceof Map<?, ?> m) {
                Map<String, Object> metrics = (Map<String, Object>) m.get("metrics");
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("status", m.get("status"));
                entry.put("verdict", metrics != null ? metrics.get("verdict") : null);
                modelsSummary.put(k, entry);
            }
        });

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("reference_date", analysis.referenceDate);
        ctx.put("kpis", kpis);
        ctx.put("impact_totals", impFlat);
        ctx.put("top_risks", topRisks);
        ctx.put("risk_counts", counts);
        ctx.put("models", modelsSummary);
        ctx.put("note", "Machine, maintenance, supplier, inventory, quality, workforce and order data are synthetic; production logs come from the uploaded file.");
        return ctx;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> answer(String question, List<Map<String, String>> history, Map<String, Object> context) {
        try {
            String ctxJson = objectMapper.writeValueAsString(context);
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT + "\n\nCONTEXT:\n" + ctxJson));
            int start = Math.max(0, history.size() - 10);
            for (int i = start; i < history.size(); i++) {
                messages.add(history.get(i));
            }
            messages.add(Map.of("role", "user", "content", question));

            String text = ollamaService.chat(messages, false);
            List<String> warnings = unverifiedNumbers(text, context);
            List<String> msgs = warnings.isEmpty() ? List.of() : List.of(
                    "Numbers not found in the factory data: " + String.join(", ", warnings) + ". Treat them as unverified."
            );
            return Map.of("content", text, "source", "ollama", "warnings", msgs);
        } catch (OllamaUnavailableException ex) {
            List<Map<String, Object>> top = ((List<Map<String, Object>>) context.get("top_risks")).stream().limit(5).toList();
            String lines = top.stream()
                    .map(r -> "- " + r.get("title") + " (" + r.get("severity") + ", score " + r.get("score") + "): " + r.get("reason"))
                    .collect(Collectors.joining("\n"));
            Map<String, Long> rc = (Map<String, Long>) context.get("risk_counts");
            String text = "The AI model is not available, so here is a summary straight from the data.\n\n"
                    + "As of " + context.get("reference_date") + " there are " + rc.get("high") + " high and " + rc.get("medium")
                    + " medium risks. The top ones:\n" + lines + "\n\nOpen a risk on the AI Recommendations page for rule-based actions.";
            return Map.of("content", text, "source", "fallback", "warnings", List.of(ex.getMessage()));
        } catch (Exception ex) {
            return Map.of("content", "Failed to build context: " + ex.getMessage(), "source", "fallback", "warnings", List.of(ex.getMessage()));
        }
    }
}
