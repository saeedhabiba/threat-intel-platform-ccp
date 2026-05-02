package com.threatintel.ingestion.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.threatintel.ingestion.model.ThreatData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class ThreatIntelService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${threat-intel.abuseipdb.url}")
    private String abuseIpDbUrl;

    @Value("${threat-intel.abuseipdb.api-key}")
    private String abuseIpDbKey;

    @Value("${threat-intel.alienvault.url}")
    private String alienVaultUrl;

    @Value("${threat-intel.alienvault.api-key}")
    private String alienVaultKey;

    @Value("${use-mock-api:true}")
    private boolean useMockApi;

    /**
     * Fetch from AbuseIPDB with retry logic (3 attempts, 2s delay)
     */
    @Retryable(
        retryFor = {Exception.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 2000, multiplier = 1.5)
    )
    public ThreatData fetchFromAbuseIPDB() {
        log.info("Fetching threat data from AbuseIPDB...");

        if (useMockApi || "MOCK_KEY".equals(abuseIpDbKey)) {
            log.info("Using MOCK AbuseIPDB data");
            return buildMockAbuseIPDBData();
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Key", abuseIpDbKey);
            headers.set("Accept", "application/json");
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                abuseIpDbUrl + "?confidenceMinimum=75&limit=50",
                HttpMethod.GET,
                entity,
                String.class
            );

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode dataArray = root.path("data");
            List<Map<String, Object>> entries = new ArrayList<>();

            for (JsonNode item : dataArray) {
                Map<String, Object> entry = new HashMap<>();
                entry.put("ipAddress", item.path("ipAddress").asText());
                entry.put("abuseConfidenceScore", item.path("abuseConfidenceScore").asInt());
                entry.put("countryCode", item.path("countryCode").asText());
                entry.put("lastReportedAt", item.path("lastReportedAt").asText());
                entries.add(entry);
            }

            return ThreatData.builder()
                .source("ABUSEIPDB")
                .fetchedAt(LocalDateTime.now())
                .rawEntries(entries)
                .totalEntries(entries.size())
                .status("SUCCESS")
                .build();

        } catch (Exception e) {
            log.error("Error fetching from AbuseIPDB: {}", e.getMessage());
            throw new RuntimeException("AbuseIPDB fetch failed: " + e.getMessage(), e);
        }
    }

    /**
     * Fetch from AlienVault OTX with retry logic
     */
    @Retryable(
        retryFor = {Exception.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 2000, multiplier = 1.5)
    )
    public ThreatData fetchFromAlienVault() {
        log.info("Fetching threat data from AlienVault...");

        if (useMockApi || "MOCK_KEY".equals(alienVaultKey)) {
            log.info("Using MOCK AlienVault data");
            return buildMockAlienVaultData();
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-OTX-API-KEY", alienVaultKey);
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                alienVaultUrl,
                HttpMethod.GET,
                entity,
                String.class
            );

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode results = root.path("results");
            List<Map<String, Object>> entries = new ArrayList<>();

            for (JsonNode pulse : results) {
                JsonNode indicators = pulse.path("indicators");
                for (JsonNode ind : indicators) {
                    Map<String, Object> entry = new HashMap<>();
                    entry.put("indicator", ind.path("indicator").asText());
                    entry.put("type", ind.path("type").asText());
                    entry.put("description", ind.path("description").asText(""));
                    entry.put("pulseName", pulse.path("name").asText());
                    entries.add(entry);
                }
            }

            return ThreatData.builder()
                .source("ALIENVAULT")
                .fetchedAt(LocalDateTime.now())
                .rawEntries(entries)
                .totalEntries(entries.size())
                .status("SUCCESS")
                .build();

        } catch (Exception e) {
            log.error("Error fetching from AlienVault: {}", e.getMessage());
            throw new RuntimeException("AlienVault fetch failed: " + e.getMessage(), e);
        }
    }

    /**
     * Recovery method when all retries are exhausted
     */
    @Recover
    public ThreatData recoverFetch(Exception e, String source) {
        log.error("All retries exhausted for source {}. Returning error response.", source);
        return ThreatData.builder()
            .source(source)
            .fetchedAt(LocalDateTime.now())
            .rawEntries(Collections.emptyList())
            .totalEntries(0)
            .status("FAILED")
            .errorMessage(e.getMessage())
            .build();
    }

    // ─── Mock Data Builders ─────────────────────────────────────────────────

    private ThreatData buildMockAbuseIPDBData() {
        List<Map<String, Object>> mockEntries = new ArrayList<>();

        String[][] mockIPs = {
            {"192.168.1.100", "95", "CN"},
            {"10.0.0.55",     "87", "RU"},
            {"172.16.0.200",  "76", "KP"},
            {"198.51.100.42", "99", "US"},
            {"203.0.113.15",  "63", "BR"},
            {"45.33.32.156",  "88", "DE"},
            {"91.108.4.20",   "72", "UA"},
            {"104.16.132.229","55", "FR"},
            {"185.220.101.3", "93", "NL"},
            {"37.120.131.185","81", "GB"}
        };

        for (String[] ip : mockIPs) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("ipAddress", ip[0]);
            entry.put("abuseConfidenceScore", Integer.parseInt(ip[1]));
            entry.put("countryCode", ip[2]);
            entry.put("lastReportedAt", LocalDateTime.now().minusHours(
                new Random().nextInt(48)).toString());
            mockEntries.add(entry);
        }

        return ThreatData.builder()
            .source("ABUSEIPDB")
            .fetchedAt(LocalDateTime.now())
            .rawEntries(mockEntries)
            .totalEntries(mockEntries.size())
            .status("SUCCESS")
            .build();
    }

    private ThreatData buildMockAlienVaultData() {
        List<Map<String, Object>> mockEntries = new ArrayList<>();

        Object[][] mockIndicators = {
            {"malware.example.com",   "domain",    "Malware C2 domain"},
            {"phishing.badsite.net",  "domain",    "Phishing campaign"},
            {"192.168.50.100",        "IPv4",      "Botnet node"},
            {"evil-cdn.xyz",          "domain",    "Drive-by download"},
            {"10.20.30.40",           "IPv4",      "Port scan origin"},
            {"ransomware-c2.ru",      "hostname",  "Ransomware C2"},
            {"185.234.216.58",        "IPv4",      "TOR exit node"},
            {"cryptominer.biz",       "domain",    "Crypto mining script"},
            {"172.100.200.5",         "IPv4",      "DDoS amplifier"},
            {"spyware-hub.cn",        "domain",    "Spyware distribution"}
        };

        for (Object[] ind : mockIndicators) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("indicator", ind[0]);
            entry.put("type", ind[1]);
            entry.put("description", ind[2]);
            entry.put("pulseName", "Mock Threat Intelligence Pulse");
            mockEntries.add(entry);
        }

        return ThreatData.builder()
            .source("ALIENVAULT")
            .fetchedAt(LocalDateTime.now())
            .rawEntries(mockEntries)
            .totalEntries(mockEntries.size())
            .status("SUCCESS")
            .build();
    }
}
