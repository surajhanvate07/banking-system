package com.suraj.banking.fraud_detection.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_assessments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String referenceId;             // links to transaction

    @Column(nullable = false)
    private String sourceAccountNumber;

    @Column(nullable = false)
    private String initiatedBy;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    // Score from 0 (clean) to 100 (definitely fraud)
    @Column(nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RiskLevel riskLevel;

    // Comma-separated list of rules that fired
    @Column(columnDefinition = "TEXT")
    private String triggeredRules;

    // Was a fraud alert published to Kafka?
    @Column(nullable = false)
    private boolean alertPublished;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime assessedAt;

    public enum RiskLevel {
        LOW,        // score 0-30
        MEDIUM,     // score 31-60
        HIGH,       // score 61-85
        CRITICAL    // score 86-100
    }
}
