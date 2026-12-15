package com.autointel.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "autointel")
public class AppProperties {

    private String dataDir = "data";
    private String uploadDir = "uploads";
    private String corsOrigins = "http://localhost:5173,http://127.0.0.1:5173,http://localhost:4173";
    private final Jwt jwt = new Jwt();
    private final Ollama ollama = new Ollama();

    public String getDataDir() { return dataDir; }
    public void setDataDir(String dataDir) { this.dataDir = dataDir; }

    public String getUploadDir() { return uploadDir; }
    public void setUploadDir(String uploadDir) { this.uploadDir = uploadDir; }

    public String getCorsOrigins() { return corsOrigins; }
    public void setCorsOrigins(String corsOrigins) { this.corsOrigins = corsOrigins; }

    public List<String> getCorsOriginList() {
        return Arrays.stream(corsOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public Path resolveDataPath() {
        return Paths.get(dataDir).toAbsolutePath().normalize();
    }

    public Path resolveUploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public Jwt getJwt() { return jwt; }
    public Ollama getOllama() { return ollama; }

    public static class Jwt {
        private String secret = "";
        private int expireMinutes = 720;

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }

        public int getExpireMinutes() { return expireMinutes; }
        public void setExpireMinutes(int expireMinutes) { this.expireMinutes = expireMinutes; }
    }

    public static class Ollama {
        private String url = "http://localhost:11434";
        private String model = "llama3.1:8b";
        private int timeoutSeconds = 120;

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }

        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }

        public int getTimeoutSeconds() { return timeoutSeconds; }
        public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    }
}
