package com.threatintel.extraction.service;

import com.threatintel.extraction.model.IOC;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
@Slf4j
public class ExtractionService {

    // RFC-compliant IP address pattern
    private static final Pattern IP_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
        "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    );

    // Domain name pattern (includes subdomains)
    private static final Pattern DOMAIN_PATTERN = Pattern.compile(
        "^(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)" +
        "+[a-zA-Z]{2,}$"
    );

    // Private IP ranges to filter out (RFC 1918)
    private static final List<String> PRIVATE_PREFIXES = Arrays.asList(
        "10.", "192.168.", "172.16.", "172.17.", "172.18.",
        "127.", "0.", "255."
    );

    /**
     * Extract IOCs from AbuseIPDB format raw data.
     */
    public List<IOC> extractFromAbuseIPDB(List<Map<String, Object>> rawEntries) {
        List<IOC> iocs = new ArrayList<>();

        for (Map<String, Object> entry : rawEntries) {
            String ip = String.valueOf(entry.getOrDefault("ipAddress", ""));

            if (isValidIP(ip) && !isPrivateIP(ip)) {
                IOC ioc = IOC.builder()
                    .value(ip)
                    .type(IOC.IOCType.IP_ADDRESS)
                    .source("ABUSEIPDB")
                    .description("Abuse confidence: " + entry.getOrDefault("abuseConfidenceScore", "N/A")
                        + " | Country: " + entry.getOrDefault("countryCode", "N/A"))
                    .extractedAt(LocalDateTime.now())
                    .valid(true)
                    .build();
                iocs.add(ioc);
            } else {
                log.debug("Skipping invalid or private IP: {}", ip);
            }
        }

        log.info("Extracted {} valid IOCs from AbuseIPDB ({} raw entries)",
            iocs.size(), rawEntries.size());
        return iocs;
    }

    /**
     * Extract IOCs from AlienVault OTX format raw data.
     */
    public List<IOC> extractFromAlienVault(List<Map<String, Object>> rawEntries) {
        List<IOC> iocs = new ArrayList<>();

        for (Map<String, Object> entry : rawEntries) {
            String indicator = String.valueOf(entry.getOrDefault("indicator", ""));
            String type = String.valueOf(entry.getOrDefault("type", ""));
            String description = String.valueOf(entry.getOrDefault("description", ""));

            IOC.IOCType iocType = resolveAlienVaultType(type, indicator);

            if (iocType == IOC.IOCType.UNKNOWN) {
                log.debug("Skipping unknown type indicator: {}", indicator);
                continue;
            }

            boolean valid = validateIndicator(indicator, iocType);

            IOC ioc = IOC.builder()
                .value(indicator)
                .type(iocType)
                .source("ALIENVAULT")
                .description(description.isEmpty() ? "AlienVault OTX indicator" : description)
                .extractedAt(LocalDateTime.now())
                .valid(valid)
                .build();

            if (valid) {
                iocs.add(ioc);
            }
        }

        log.info("Extracted {} valid IOCs from AlienVault ({} raw entries)",
            iocs.size(), rawEntries.size());
        return iocs;
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private IOC.IOCType resolveAlienVaultType(String type, String indicator) {
        switch (type.toLowerCase()) {
            case "ipv4":
            case "ipv6":
                return IOC.IOCType.IP_ADDRESS;
            case "domain":
                return IOC.IOCType.DOMAIN;
            case "hostname":
                return IOC.IOCType.HOSTNAME;
            default:
                // Auto-detect by format
                if (isValidIP(indicator)) return IOC.IOCType.IP_ADDRESS;
                if (isValidDomain(indicator)) return IOC.IOCType.DOMAIN;
                return IOC.IOCType.UNKNOWN;
        }
    }

    private boolean validateIndicator(String indicator, IOC.IOCType type) {
        if (indicator == null || indicator.isBlank()) return false;
        return switch (type) {
            case IP_ADDRESS -> isValidIP(indicator) && !isPrivateIP(indicator);
            case DOMAIN, HOSTNAME -> isValidDomain(indicator);
            default -> false;
        };
    }

    public boolean isValidIP(String ip) {
        if (ip == null || ip.isBlank()) return false;
        return IP_PATTERN.matcher(ip.trim()).matches();
    }

    public boolean isValidDomain(String domain) {
        if (domain == null || domain.isBlank()) return false;
        return DOMAIN_PATTERN.matcher(domain.trim()).matches();
    }

    public boolean isPrivateIP(String ip) {
        for (String prefix : PRIVATE_PREFIXES) {
            if (ip.startsWith(prefix)) return true;
        }
        return false;
    }
}
