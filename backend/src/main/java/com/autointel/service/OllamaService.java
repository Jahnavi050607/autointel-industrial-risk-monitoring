package com.autointel.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.autointel.config.AppProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class OllamaService {

    public static class OllamaUnavailableException extends RuntimeException {
        public OllamaUnavailableException(String message) {
            super(message);
        }
    }

    private final AppProperties props;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OllamaService(AppProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    public Map<String, Object> status() {
        String url = props.getOllama().getUrl();
        String model = props.getOllama().getModel();
        List<String> models = new ArrayList<>();
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url + "/api/tags"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new RuntimeException("HTTP " + resp.statusCode());
            }
            Map<String, Object> body = objectMapper.readValue(resp.body(), new TypeReference<>() {});
            Object rawModels = body.get("models");
            if (rawModels instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m && m.get("name") != null) {
                        models.add(String.valueOf(m.get("name")));
                    }
                }
            }
        } catch (Exception ex) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("available", false);
            res.put("url", url);
            res.put("model", model);
            res.put("model_installed", false);
            res.put("models", List.of());
            res.put("message", "Ollama is not running at " + url + ". Start it with 'ollama serve' (or open the Ollama app).");
            return res;
        }

        boolean installed = models.contains(model)
                || models.contains(model + ":latest")
                || (!model.contains(":") && models.stream().anyMatch(m -> m.startsWith(model + ":")));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("available", true);
        res.put("url", url);
        res.put("model", model);
        res.put("model_installed", installed);
        res.put("models", models);
        res.put("message", installed
                ? "Ready."
                : "Ollama is running but '" + model + "' is not installed. Run: ollama pull " + model);
        return res;
    }

    public String chat(List<Map<String, String>> messages, boolean jsonMode) {
        Map<String, Object> st = status();
        if (!Boolean.TRUE.equals(st.get("available")) || !Boolean.TRUE.equals(st.get("model_installed"))) {
            throw new OllamaUnavailableException(String.valueOf(st.get("message")));
        }

        String url = props.getOllama().getUrl();
        String model = props.getOllama().getModel();
        int timeout = props.getOllama().getTimeoutSeconds();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("stream", false);
        payload.put("options", Map.of("temperature", 0.2));
        if (jsonMode) {
            payload.put("format", "json");
        }

        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url + "/api/chat"))
                    .timeout(Duration.ofSeconds(timeout))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new OllamaUnavailableException("Ollama request failed: HTTP " + resp.statusCode());
            }
            Map<String, Object> body = objectMapper.readValue(resp.body(), new TypeReference<>() {});
            Object msgObj = body.get("message");
            if (msgObj instanceof Map<?, ?> msg && msg.get("content") != null) {
                return String.valueOf(msg.get("content"));
            }
            throw new OllamaUnavailableException("Ollama returned an empty response.");
        } catch (HttpTimeoutException ex) {
            throw new OllamaUnavailableException("Ollama did not answer within " + timeout + " seconds. The model may still be loading; try again.");
        } catch (OllamaUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new OllamaUnavailableException("Ollama request failed: " + ex.getMessage());
        }
    }
}
