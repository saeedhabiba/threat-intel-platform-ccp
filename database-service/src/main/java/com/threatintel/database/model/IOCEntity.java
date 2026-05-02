package com.threatintel.database.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "ioc",
       uniqueConstraints = @UniqueConstraint(columnNames = {"value", "source"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IOCEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IOCType type;

    @Column(nullable = false, length = 50)
    private String source;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "severity_score", nullable = false)
    private int severityScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Column(name = "ranking_reason", columnDefinition = "TEXT")
    private String rankingReason;

    @Column(name = "extracted_at")
    private LocalDateTime extractedAt;

    @Column(name = "ranked_at")
    private LocalDateTime rankedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum IOCType {
        IP_ADDRESS, DOMAIN, HOSTNAME, UNKNOWN
    }

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }
}
