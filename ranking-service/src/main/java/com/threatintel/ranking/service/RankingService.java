package com.threatintel.ranking.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.threatintel.ranking.model.RankedIOC;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

@Service
@Slf4j
@RequiredArgsConstructor
public class RankingService {

    private final RestTemplate restTemplate;

    @Value("${threat-intel.database-service-url}")
    private String databaseServiceUrl;

    // High-risk TLDs
    private static final List<String> HIGH_RISK_TLDS = Arrays.asList(
        ".ru", ".cn", ".kp", ".ir", ".xyz", ".tk", ".top", ".click"
    );

    // Known malicious domain keywords
    private static final List<String> MALICIOUS_KEYWORDS = Arrays.asList(
        "malware", "phish", "ransomware", "botnet", "evil", "hack",
        "exploit", "payload", "c2", "c&c", "cryptominer", "spyware"
    );

    /**
     * Calculate severity score for an IOC using a multi-factor algorithm.
     * Score range: 0-100
     * Severity mapping:
     *   0-25  → LOW
     *   26-50 → MEDIUM
     *   51-75 → HIGH
     *   76-100 → CRITICAL
     */
    public RankedIOC rankIOC(IOCInput ioc) {
        log.info("Ranking IOC: {} (type: {})", ioc.getValue(), ioc.getType());

        int score = calculateScore(ioc);
        RankedIOC.Severity severity = mapScoreToSeverity(score);
        String reason = buildRankingReason(ioc, score);

        RankedIOC ranked = RankedIOC.builder()
            .value(ioc.getValue())
            .type(resolveType(ioc.getType()))
            .source(ioc.getSource())
            .description(ioc.getDescription())
            .extractedAt(ioc.getExtractedAt())
            .severityScore(score)
            .severity(severity)
            .rankedAt(LocalDateTime.now())
            .rankingReason(reason)
            .build();

        log.info("IOC {} scored {}/100 → {}", ioc.getValue(), score, severity);

        // Forward to database service
        forwardToDatabaseService(ranked);

        return ranked;
    }

    // ─── Scoring Algorithm ───────────────────────────────────────────────────

    private int calculateScore(IOCInput ioc) {
        int score = 0;
        String value = ioc.getValue().toLowerCase();
        String source = ioc.getSource();

        // Base score by source reputation
        if ("ABUSEIPDB".equalsIgnoreCase(source)) {
            score += 30;  // AbuseIPDB already pre-filtered by confidence
        } else if ("ALIENVAULT".equalsIgnoreCase(source)) {
            score += 25;
        }

        // Score adjustments by IOC type
        String type = ioc.getType();
        if ("IP_ADDRESS".equalsIgnoreCase(type)) {
            score += 20;  // IPs are generally higher risk
            // Check for known suspicious ranges
            if (value.startsWith("185.") || value.startsWith("91.") || value.startsWith("45.33")) {
                score += 15;
            }
        } else if ("DOMAIN".equalsIgnoreCase(type) || "HOSTNAME".equalsIgnoreCase(type)) {
            score += 10;
            // Check high-risk TLDs
            for (String tld : HIGH_RISK_TLDS) {
                if (value.endsWith(tld)) {
                    score += 20;
                    break;
                }
            }
            // Check malicious keywords in domain
            for (String keyword : MALICIOUS_KEYWORDS) {
                if (value.contains(keyword)) {
                    score += 15;
                    break;
                }
            }
        }

        // Description-based scoring
        if (ioc.getDescription() != null) {
            String desc = ioc.getDescription().toLowerCase();
            if (desc.contains("ransomware") || desc.contains("apt")) score += 15;
            else if (desc.contains("malware") || desc.contains("botnet")) score += 12;
            else if (desc.contains("phish")) score += 10;
            else if (desc.contains("scan") || desc.contains("probe")) score += 5;
        }

        // Add a small random variance to simulate real ranking API behavior
        score += new Random().nextInt(10);

        return Math.min(score, 100); // Cap at 100
    }

    private RankedIOC.Severity mapScoreToSeverity(int score) {
        if (score >= 76) return RankedIOC.Severity.CRITICAL;
        if (score >= 51) return RankedIOC.Severity.HIGH;
        if (score >= 26) return RankedIOC.Severity.MEDIUM;
        return RankedIOC.Severity.LOW;
    }

    private String buildRankingReason(IOCInput ioc, int score) {
        StringBuilder sb = new StringBuilder();
        sb.append("Source: ").append(ioc.getSource()).append("; ");
        sb.append("Type: ").append(ioc.getType()).append("; ");
        sb.append("Score factors: base reputation + type risk + keyword analysis; ");
        sb.append("Final score: ").append(score);
        return sb.toString();
    }

    private RankedIOC.IOCType resolveType(String type) {
        if (type == null) return RankedIOC.IOCType.UNKNOWN;
        return switch (type.toUpperCase()) {
            case "IP_ADDRESS" -> RankedIOC.IOCType.IP_ADDRESS;
            case "DOMAIN" -> RankedIOC.IOCType.DOMAIN;
            case "HOSTNAME" -> RankedIOC.IOCType.HOSTNAME;
            default -> RankedIOC.IOCType.UNKNOWN;
        };
    }

    private void forwardToDatabaseService(RankedIOC rankedIOC) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<RankedIOC> request = new HttpEntity<>(rankedIOC, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                databaseServiceUrl + "/api/iocs/store",
                request,
                String.class
            );
            log.info("Stored ranked IOC {} in database. Status: {}",
                rankedIOC.getValue(), response.getStatusCode());
        } catch (Exception e) {
            log.error("Failed to store IOC {} in database: {}",
                rankedIOC.getValue(), e.getMessage());
        }
    }

    // ─── Inner DTO ───────────────────────────────────────────────────────────

    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IOCInput {
        private String value;
        private String type;
        private String source;
        private String description;
        private LocalDateTime extractedAt;
        private boolean valid;
        private String messageId;
    }
}
