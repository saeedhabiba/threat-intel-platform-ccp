package com.threatintel.ingestion.service;

import com.threatintel.ingestion.model.ThreatData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class IngestionOrchestrator {

    private final ThreatIntelService threatIntelService;
    private final RestTemplate restTemplate;

    @Value("${threat-intel.extraction-service-url}")
    private String extractionServiceUrl;

    /**
     * Full ingestion pipeline: fetch from both sources, forward to extraction service.
     * Returns summary of what was ingested.
     */
    public List<ThreatData> runIngestionPipeline() {
        log.info("=== Starting Ingestion Pipeline ===");
        List<ThreatData> results = new ArrayList<>();

        // Fetch from AbuseIPDB
        try {
            ThreatData abuseData = threatIntelService.fetchFromAbuseIPDB();
            results.add(abuseData);
            if ("SUCCESS".equals(abuseData.getStatus())) {
                forwardToExtractionService(abuseData);
            }
        } catch (Exception e) {
            log.error("AbuseIPDB pipeline step failed: {}", e.getMessage());
        }

        // Fetch from AlienVault
        try {
            ThreatData alienData = threatIntelService.fetchFromAlienVault();
            results.add(alienData);
            if ("SUCCESS".equals(alienData.getStatus())) {
                forwardToExtractionService(alienData);
            }
        } catch (Exception e) {
            log.error("AlienVault pipeline step failed: {}", e.getMessage());
        }

        log.info("=== Ingestion Pipeline Complete. Processed {} sources ===", results.size());
        return results;
    }

    /**
     * Forward raw threat data to extraction service via REST.
     */
    private void forwardToExtractionService(ThreatData threatData) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<ThreatData> request = new HttpEntity<>(threatData, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                extractionServiceUrl + "/api/extract",
                request,
                String.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Successfully forwarded {} entries from {} to extraction service",
                    threatData.getTotalEntries(), threatData.getSource());
            } else {
                log.warn("Extraction service responded with status: {}", response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("Failed to forward data to extraction service: {}", e.getMessage());
            // Don't re-throw – pipeline continues even if one step fails
        }
    }

    /**
     * Scheduled auto-ingestion every 5 minutes (can be disabled via config).
     * Cron: every 5 minutes
     */
    @Scheduled(fixedRateString = "${ingestion.schedule-ms:300000}")
    public void scheduledIngestion() {
        log.info("Scheduled ingestion triggered...");
        runIngestionPipeline();
    }
}
