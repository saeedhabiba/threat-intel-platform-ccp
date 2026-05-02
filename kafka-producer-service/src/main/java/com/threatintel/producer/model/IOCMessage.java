package com.threatintel.producer.model;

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
public class IOCMessage {

    public enum IOCType {
        IP_ADDRESS, DOMAIN, HOSTNAME, UNKNOWN
    }

    private String value;
    private IOCType type;
    private String source;
    private String description;
    private LocalDateTime extractedAt;
    private boolean valid;
    private String messageId;     // Unique ID for deduplication
}
