package com.threatintel.ranking.model;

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
public class RankedIOC {

    public enum IOCType {
        IP_ADDRESS, DOMAIN, HOSTNAME, UNKNOWN
    }

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }

    private String value;
    private IOCType type;
    private String source;
    private String description;
    private LocalDateTime extractedAt;
    private int severityScore;         // 0-100
    private Severity severity;         // LOW / MEDIUM / HIGH / CRITICAL
    private LocalDateTime rankedAt;
    private String rankingReason;
}
