package com.threatintel.ingestion.controller;

import com.threatintel.ingestion.model.ThreatData;
import com.threatintel.ingestion.service.IngestionOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ingest")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class IngestionController {

    private final IngestionOrchestrator orchestrator;

    /**
     * POST /api/ingest/start
     * Manually trigger the full ingestion pipeline.
     */
    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> startIngestion() {
        log.info("Manual ingestion trigger received");
        List<ThreatData> results = orchestrator.runIngestionPipeline();

        int totalEntries = results.stream()
            .mapToInt(ThreatData::getTotalEntries)
            .sum();

        long successCount = results.stream()
            .filter(r -> "SUCCESS".equals(r.getStatus()))
            .count();

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Ingestion pipeline completed");
        response.put("sourcesProcessed", results.size());
        response.put("successfulSources", successCount);
        response.put("totalEntriesFetched", totalEntries);
        response.put("results", results);

        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/ingest/health
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> status = new HashMap<>();
        status.put("service", "ingestion-service");
        status.put("status", "UP");
        status.put("port", "8081");
        return ResponseEntity.ok(status);
    }
}
