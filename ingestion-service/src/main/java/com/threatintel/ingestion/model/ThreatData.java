package com.threatintel.ingestion.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ThreatData {

    private String source;           // "ABUSEIPDB" or "ALIENVAULT"
    private LocalDateTime fetchedAt;
    private List<Map<String, Object>> rawEntries;
    private int totalEntries;
    private String status;           // "SUCCESS" or "FAILED"
    private String errorMessage;
}
