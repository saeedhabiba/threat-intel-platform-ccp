package com.threatintel.database.controller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.threatintel.database.model.IOCEntity;
import com.threatintel.database.service.IOCService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/iocs")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")   // Allow frontend access
public class IOCController {

    private final IOCService iocService;

    /**
     * POST /api/iocs/store
     * Called by ranking service to persist a ranked IOC.
     */
    @PostMapping("/store")
    public ResponseEntity<IOCEntity> storeIOC(@RequestBody RankedIOCRequest request) {
        log.info("Storing IOC: {} with severity: {}", request.getValue(), request.getSeverity());

        IOCEntity entity = mapToEntity(request);
        IOCEntity saved = iocService.storeIOC(entity);
        return ResponseEntity.ok(saved);
    }

    /**
     * GET /api/iocs
     * List all IOCs. Supports ?severity=HIGH and ?search=<query>
     * Used by frontend.
     */
    @GetMapping
    public ResponseEntity<List<IOCEntity>> getAllIOCs(
        @RequestParam(required = false) String severity,
        @RequestParam(required = false) String search
    ) {
        List<IOCEntity> result;

        if (search != null && !search.isBlank()) {
            result = iocService.searchIOCs(search);
        } else if (severity != null && !severity.isBlank()) {
            result = iocService.getIOCsBySeverity(severity);
        } else {
            result = iocService.getAllIOCs();
        }

        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/iocs/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<IOCEntity> getIOCById(@PathVariable Long id) {
        Optional<IOCEntity> ioc = iocService.getIOCById(id);
        return ioc.map(ResponseEntity::ok)
                  .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/iocs/high-risk
     * Return HIGH + CRITICAL severity IOCs. Used by frontend analytics.
     */
    @GetMapping("/high-risk")
    public ResponseEntity<List<IOCEntity>> getHighRiskIOCs() {
        return ResponseEntity.ok(iocService.getHighRiskIOCs());
    }

    /**
     * GET /api/iocs/recent?limit=10
     */
    @GetMapping("/recent")
    public ResponseEntity<List<IOCEntity>> getRecentIOCs(
        @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(iocService.getRecentIOCs(limit));
    }

    /**
     * GET /api/iocs/analytics
     * Summary statistics for frontend dashboard.
     */
    @GetMapping("/analytics")
    public ResponseEntity<Map<String, Object>> getAnalytics() {
        return ResponseEntity.ok(iocService.getAnalytics());
    }

    /**
     * GET /api/iocs/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "service", "database-service",
            "status", "UP",
            "port", "8086"
        ));
    }

    // ─── DTO Mapping ─────────────────────────────────────────────────────────

    private IOCEntity mapToEntity(RankedIOCRequest r) {
        IOCEntity.IOCType type;
        try {
            type = IOCEntity.IOCType.valueOf(r.getType() != null ? r.getType() : "UNKNOWN");
        } catch (IllegalArgumentException e) {
            type = IOCEntity.IOCType.UNKNOWN;
        }

        IOCEntity.Severity severity;
        try {
            severity = IOCEntity.Severity.valueOf(r.getSeverity() != null ? r.getSeverity() : "LOW");
        } catch (IllegalArgumentException e) {
            severity = IOCEntity.Severity.LOW;
        }

        return IOCEntity.builder()
            .value(r.getValue())
            .type(type)
            .source(r.getSource())
            .description(r.getDescription())
            .severityScore(r.getSeverityScore())
            .severity(severity)
            .rankingReason(r.getRankingReason())
            .extractedAt(r.getExtractedAt())
            .rankedAt(r.getRankedAt())
            .build();
    }

    // ─── Inner Request DTO ────────────────────────────────────────────────────

    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RankedIOCRequest {
        private String value;
        private String type;
        private String source;
        private String description;
        private int severityScore;
        private String severity;
        private String rankingReason;
        private LocalDateTime extractedAt;
        private LocalDateTime rankedAt;
    }
}
