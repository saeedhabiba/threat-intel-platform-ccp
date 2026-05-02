package com.threatintel.extraction.controller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.threatintel.extraction.model.IOC;
import com.threatintel.extraction.service.ExtractionService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/extract")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ExtractionController {

    private final ExtractionService extractionService;
    private final RestTemplate restTemplate;

    @Value("${threat-intel.kafka-producer-url}")
    private String kafkaProducerUrl;

    /**
     * POST /api/extract
     * Receive raw threat data, extract IOCs, forward to Kafka producer.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> extract(@RequestBody ThreatDataRequest request) {
        log.info("Received extraction request from source: {}", request.getSource());

        List<IOC> extractedIocs;

        try {
            if ("ABUSEIPDB".equals(request.getSource())) {
                extractedIocs = extractionService.extractFromAbuseIPDB(request.getRawEntries());
            } else if ("ALIENVAULT".equals(request.getSource())) {
                extractedIocs = extractionService.extractFromAlienVault(request.getRawEntries());
            } else {
                return ResponseEntity.badRequest()
                    .body(Map.of("error", "Unknown source: " + request.getSource()));
            }

            // Forward extracted IOCs to Kafka producer service
            forwardToKafkaProducer(extractedIocs);

            Map<String, Object> response = new HashMap<>();
            response.put("source", request.getSource());
            response.put("extractedCount", extractedIocs.size());
            response.put("iocs", extractedIocs);
            response.put("status", "SUCCESS");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Extraction failed: {}", e.getMessage());
            return ResponseEntity.internalServerError()
                .body(Map.of("error", e.getMessage(), "status", "FAILED"));
        }
    }

    /**
     * GET /api/extract/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "service", "extraction-service",
            "status", "UP",
            "port", "8082"
        ));
    }

    private void forwardToKafkaProducer(List<IOC> iocs) {
        if (iocs.isEmpty()) {
            log.info("No IOCs to forward to Kafka producer");
            return;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<List<IOC>> request = new HttpEntity<>(iocs, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                kafkaProducerUrl + "/api/produce",
                request,
                String.class
            );
            log.info("Forwarded {} IOCs to Kafka producer. Status: {}",
                iocs.size(), response.getStatusCode());
        } catch (Exception e) {
            log.error("Failed to forward to Kafka producer: {}", e.getMessage());
        }
    }

    // ─── Inner DTO ──────────────────────────────────────────────────────────

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ThreatDataRequest {
        private String source;
        private List<Map<String, Object>> rawEntries;
    }
}
