package org.example.sclab4.controller;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/healthz")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public HealthController(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @GetMapping("/live")
    public ResponseEntity<Map<String, String>> livenessCheck() {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("status", "alive");
        response.put("timestamp", Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/ready")
    public ResponseEntity<Map<String, String>> readinessCheck() {
        Map<String, String> response = new LinkedHashMap<>();
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            response.put("status", "ready");
            response.put("database", "connected");
            response.put("timestamp", Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString());
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            response.put("status", "not_ready");
            response.put("database", "disconnected");
            response.put("timestamp", Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }
    }
}
