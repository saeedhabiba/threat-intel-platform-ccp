package com.threatintel.extraction.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class IOC {

    public enum IOCType {
        IP_ADDRESS,
        DOMAIN,
        HOSTNAME,
        UNKNOWN
    }

    private String value;           // The actual IP or domain
    private IOCType type;           // IP_ADDRESS or DOMAIN
    private String source;          // "ABUSEIPDB" or "ALIENVAULT"
    private String description;     // Context/description
    private LocalDateTime extractedAt;
    private boolean valid;          // Passed validation
}
