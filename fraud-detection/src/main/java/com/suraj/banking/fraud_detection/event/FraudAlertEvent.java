package com.suraj.banking.fraud_detection.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudAlertEvent {

    private String referenceId;             // transaction that triggered this alert
    private String sourceAccountNumber;
    private String initiatedBy;
    private BigDecimal amount;
    private String currency;
    private int riskScore;                  // 0-100
    private RiskLevel riskLevel;            // LOW, MEDIUM, HIGH, CRITICAL
    private List<String> triggeredRules;    // which rules fired
    private LocalDateTime detectedAt;

    public enum RiskLevel {
        LOW, MEDIUM, HIGH, CRITICAL
    }
}
