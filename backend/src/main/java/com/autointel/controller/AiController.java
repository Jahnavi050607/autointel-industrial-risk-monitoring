package com.autointel.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.exception.ApiException;
import com.autointel.model.ChatMessageEntity;
import com.autointel.model.ConversationEntity;
import com.autointel.model.RecommendationEntity;
import com.autointel.model.UserEntity;
import com.autointel.repository.ChatMessageRepository;
import com.autointel.repository.ConversationRepository;
import com.autointel.repository.RecommendationRepository;
import com.autointel.service.AuthService;
import com.autointel.service.DashboardKpiService;
import com.autointel.service.ImpactAnalysisService;
import com.autointel.service.OllamaService;
import com.autointel.service.PipelineService;
import com.autointel.service.RecommendationService;
import com.autointel.service.RiskDetectionService.AnalysisResult;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    public record RecommendRequest(@NotBlank String risk_key, boolean refresh) {}
    public record ChatRequest(@NotBlank @Size(min = 1, max = 4000) String message) {}

    private final OllamaService ollamaService;
    private final PipelineService pipeline;
    private final ImpactAnalysisService impactService;
    private final RecommendationService recService;
    private final DashboardKpiService kpiService;
    private final RecommendationRepository recRepo;
    private final ConversationRepository convRepo;
    private final ChatMessageRepository msgRepo;
    private final AuthService authService;

    public AiController(
            OllamaService ollamaService,
            PipelineService pipeline,
            ImpactAnalysisService impactService,
            RecommendationService recService,
            DashboardKpiService kpiService,
            RecommendationRepository recRepo,
            ConversationRepository convRepo,
            ChatMessageRepository msgRepo,
            AuthService authService) {
        this.ollamaService = ollamaService;
        this.pipeline = pipeline;
        this.impactService = impactService;
        this.recService = recService;
        this.kpiService = kpiService;
        this.recRepo = recRepo;
        this.convRepo = convRepo;
        this.msgRepo = msgRepo;
        this.authService = authService;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return ollamaService.status();
    }

    @PostMapping("/recommend")
    @SuppressWarnings("unchecked")
    public Map<String, Object> recommend(@Valid @RequestBody RecommendRequest body) {
        AnalysisResult a = pipeline.ensureReady();
        Map<String, Object> risk = a.risks.stream()
                .filter(r -> body.risk_key().equals(r.get("key")))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Risk not found. Refresh the risk list."));

        if (!body.refresh()) {
            var cachedOpt = recRepo.findFirstByRiskKeyAndSourceOrderByIdDesc(body.risk_key(), "ollama");
            if (cachedOpt.isPresent()) {
                RecommendationEntity cached = cachedOpt.get();
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("risk", risk);
                out.put("source", cached.getSource());
                out.put("model", cached.getModel());
                out.put("content", cached.getContent());
                out.put("warnings", cached.getWarnings());
                out.put("cached", true);
                out.put("created_at", cached.getCreatedAt());
                return out;
            }
        }

        Map<String, Object> impact = impactService.riskImpact(risk, a, pipeline.getAssumptions());
        Map<String, Object> flatImpact = new LinkedHashMap<>();
        impact.forEach((k, v) -> {
            if (v instanceof Map<?, ?> m) flatImpact.put(k, m.get("value"));
            else flatImpact.put(k, null);
        });

        Map<String, Object> rec = recService.recommend(risk, flatImpact);
        RecommendationEntity row = new RecommendationEntity();
        row.setRiskKey(String.valueOf(risk.get("key")));
        row.setSource(String.valueOf(rec.get("source")));
        row.setModel((String) rec.get("model"));
        row.setContent((Map<String, Object>) rec.get("content"));
        row.setWarnings((List<String>) rec.get("warnings"));
        row = recRepo.save(row);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("risk", risk);
        out.putAll(rec);
        out.put("cached", false);
        out.put("created_at", row.getCreatedAt());
        return out;
    }

    @GetMapping("/conversations")
    public List<Map<String, Object>> conversations() {
        UserEntity user = authService.currentUser();
        return convRepo.findAllByUserIdOrderByIdDesc(user.getId()).stream()
                .map(c -> convOut(c, false))
                .toList();
    }

    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> newConversation() {
        UserEntity user = authService.currentUser();
        ConversationEntity c = new ConversationEntity();
        c.setUser(user);
        c = convRepo.save(c);
        return ResponseEntity.status(HttpStatus.CREATED).body(convOut(c, true));
    }

    @GetMapping("/conversations/{cid}")
    @Transactional(readOnly = true)
    public Map<String, Object> getConversation(@PathVariable Long cid) {
        return convOut(own(cid, authService.currentUser()), true);
    }

    @DeleteMapping("/conversations/{cid}")
    @Transactional
    public ResponseEntity<Void> deleteConversation(@PathVariable Long cid) {
        convRepo.delete(own(cid, authService.currentUser()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/conversations/{cid}/messages")
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> send(@PathVariable Long cid, @Valid @RequestBody ChatRequest body) {
        UserEntity user = authService.currentUser();
        ConversationEntity c = own(cid, user);
        AnalysisResult a = pipeline.ensureReady();
        Map<String, Object> impactTotals = (Map<String, Object>) impactService.summarize(a, pipeline.getAssumptions()).get("totals");
        Map<String, Object> ctx = recService.factoryContext(a, kpiService.kpis(a), impactTotals);

        List<Map<String, String>> history = c.getMessages().stream()
                .map(m -> Map.of("role", m.getRole(), "content", m.getContent()))
                .toList();

        ChatMessageEntity userMsg = new ChatMessageEntity();
        userMsg.setConversation(c);
        userMsg.setRole("user");
        userMsg.setContent(body.message());
        msgRepo.save(userMsg);
        c.getMessages().add(userMsg);

        if ("New conversation".equals(c.getTitle())) {
            c.setTitle(body.message().substring(0, Math.min(60, body.message().length())));
            convRepo.save(c);
        }

        Map<String, Object> res = recService.answer(body.message(), history, ctx);
        ChatMessageEntity reply = new ChatMessageEntity();
        reply.setConversation(c);
        reply.setRole("assistant");
        reply.setContent(String.valueOf(res.get("content")));
        reply.setSource(String.valueOf(res.get("source")));
        reply.setWarnings((List<String>) res.get("warnings"));
        msgRepo.save(reply);
        c.getMessages().add(reply);

        return convOut(c, true);
    }

    private ConversationEntity own(Long cid, UserEntity user) {
        ConversationEntity c = convRepo.findById(cid).orElse(null);
        if (c == null || c.getUser() == null || !c.getUser().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Conversation not found.");
        }
        return c;
    }

    private Map<String, Object> convOut(ConversationEntity c, boolean withMessages) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("id", c.getId());
        d.put("title", c.getTitle());
        d.put("created_at", c.getCreatedAt());
        if (withMessages) {
            d.put("messages", c.getMessages().stream().map(m -> {
                Map<String, Object> mm = new LinkedHashMap<>();
                mm.put("id", m.getId());
                mm.put("role", m.getRole());
                mm.put("content", m.getContent());
                mm.put("source", m.getSource());
                mm.put("warnings", m.getWarnings());
                mm.put("created_at", m.getCreatedAt());
                return mm;
            }).toList());
        }
        return d;
    }
}
