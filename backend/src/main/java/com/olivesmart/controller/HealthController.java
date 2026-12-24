package com.olivesmart.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final RestClient aiServiceRestClient;

    public HealthController(JdbcTemplate jdbcTemplate, RestClient aiServiceRestClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiServiceRestClient = aiServiceRestClient;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "olivesmart-backend");
        response.put("status", "UP");
        response.put("timestamp", Instant.now().toString());
        response.put("database", checkDatabase());
        response.put("aiService", checkAiService());
        return ResponseEntity.ok(response);
    }

    private Map<String, Object> checkDatabase() {
        Map<String, Object> db = new LinkedHashMap<>();
        try {
            String postgisVersion = jdbcTemplate.queryForObject("SELECT PostGIS_Version()", String.class);
            db.put("status", "UP");
            db.put("postgisVersion", postgisVersion);
        } catch (Exception e) {
            db.put("status", "DOWN");
            db.put("error", e.getMessage());
        }
        return db;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> checkAiService() {
        try {
            Map<String, Object> aiHealth = aiServiceRestClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(Map.class);
            if (aiHealth != null) {
                return aiHealth;
            }
            return Map.of("status", "UNKNOWN");
        } catch (Exception e) {
            Map<String, Object> down = new LinkedHashMap<>();
            down.put("status", "DOWN");
            down.put("error", e.getMessage());
            return down;
        }
    }
}
