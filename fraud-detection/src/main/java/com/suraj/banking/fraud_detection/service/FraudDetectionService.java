package com.suraj.banking.fraud_detection.service;

import com.suraj.banking.fraud_detection.config.FraudRulesConfig;
import com.suraj.banking.fraud_detection.event.FraudAlertEvent;
import com.suraj.banking.fraud_detection.event.TransactionEvent;
import com.suraj.banking.fraud_detection.model.RiskAssessment;
import com.suraj.banking.fraud_detection.repository.RiskAssessmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FraudDetectionService {

    private final RiskAssessmentRepository riskAssessmentRepository;
    private final FraudRulesConfig fraudRulesConfig;
    private final KafkaTemplate<String, FraudAlertEvent> fraudAlertKafkaTemplate;

    @Value("${kafka.topic.fraud-alert}")
    private String fraudAlertTopic;

    // ── Main entry point — called by consumer ─────────────────────────────────
    public void assess(TransactionEvent event) {
        log.info("Assessing fraud risk for transaction [{}]", event.getReferenceId());

        // Skip if already assessed (idempotency)
        if (riskAssessmentRepository.findByReferenceId(event.getReferenceId()).isPresent()) {
            log.warn("Transaction [{}] already assessed — skipping", event.getReferenceId());
            return;
        }

        // ── Run all rules ─────────────────────────────────────────────────────
        List<String> triggeredRules = new ArrayList<>();
        int riskScore = 0;

        // Rule 1 — Large Amount
        RuleResult largeAmount = checkLargeAmount(event);
        if (largeAmount.triggered()) {
            triggeredRules.add(largeAmount.ruleName());
            riskScore += largeAmount.score();
        }

        // Rule 2 — High Frequency
        RuleResult highFrequency = checkHighFrequency(event);
        if (largeAmount.triggered()) {
            triggeredRules.add(highFrequency.ruleName());
            riskScore += highFrequency.score();
        }

        // Rule 3 — Round Amount (e.g. 10000, 50000 — common in fraud)
        RuleResult roundAmount = checkRoundAmount(event);
        if (roundAmount.triggered()) {
            triggeredRules.add(roundAmount.ruleName());
            riskScore += roundAmount.score();
        }

        // Rule 4 — Self Transfer (same user, different accounts — possible layering)
        RuleResult selfTransfer = checkSelfTransfer(event);
        if (selfTransfer.triggered()) {
            triggeredRules.add(selfTransfer.ruleName());
            riskScore += selfTransfer.score();
        }

        // Cap score at 100
        riskScore = Math.min(riskScore, 100);

        // ── Determine risk level ──────────────────────────────────────────────
        RiskAssessment.RiskLevel riskLevel = determineRiskLevel(riskScore);
        log.info("Transaction [{}] risk score: {} level: {} rules: {}", event.getReferenceId(), riskScore, riskLevel, String.join(", ", triggeredRules));

        // ── Save assessment ───────────────────────────────────────────────────
        boolean alertPublished = false;
        if (riskLevel == RiskAssessment.RiskLevel.HIGH || riskLevel == RiskAssessment.RiskLevel.MEDIUM) {
            publishFraudAlert(event, riskScore, riskLevel, triggeredRules);
            alertPublished = true;
        }
    }


    // ── Rule 1: Large Amount ──────────────────────────────────────────────────
    // Transactions above threshold are inherently higher risk
    private RuleResult checkLargeAmount(TransactionEvent event) {
        double amount = event.getAmount().doubleValue();
        if (amount > fraudRulesConfig.getLargeAmountThreshold()) {
            int score = amount > fraudRulesConfig.getLargeAmountThreshold() * 2 ? 40 : 25;
            log.debug("Rule LARGE_AMOUNT triggered for [{}]: amount={}", event.getReferenceId(), amount);
            return new RuleResult(true, "LARGE_AMOUNT", score);
        }
        return RuleResult.notTriggered();
    }

    // ── Rule 2: High Frequency ────────────────────────────────────────────────
    // Too many transactions in a short window = possible card testing or money mule

    private RuleResult checkHighFrequency(TransactionEvent event) {
        LocalDateTime windowStart = LocalDateTime.now().minusMinutes(fraudRulesConfig.getVelocityWindowMinutes());

        long recentCount = riskAssessmentRepository.countRecentTransactionsByAccount(event.getSourceAccountNumber(), windowStart);

        if (recentCount >= fraudRulesConfig.getVelocityMaxTransactions()) {
            log.debug("Rule HIGH_FREQUENCY triggered for [{}]: count={} in last {}min", event.getReferenceId(), recentCount, fraudRulesConfig.getVelocityWindowMinutes());
            return new RuleResult(true, "HIGH_FREQUENCY", 35);
        }
        return RuleResult.notTriggered();
    }

    // ── Rule 3: Round Amount ──────────────────────────────────────────────────
    // Fraudsters often use round numbers to test accounts

    private RuleResult checkRoundAmount(TransactionEvent event) {
        BigDecimal amount = event.getAmount();
        if (amount.remainder(BigDecimal.valueOf(1000)).compareTo(BigDecimal.ZERO) == 0 && amount.compareTo(BigDecimal.valueOf(10000)) >= 0) {
            log.debug("Rule ROUND_AMOUNT triggered for [{}]: amount={}", event.getReferenceId(), amount);
            return new RuleResult(true, "ROUND_AMOUNT", 15);
        }
        return RuleResult.notTriggered();
    }

    // ── Rule 4: Self Transfer ─────────────────────────────────────────────────
    // Transferring to own account repeatedly = possible structuring

    private RuleResult checkSelfTransfer(TransactionEvent event) {
        // In a real system you'd call account-service to check ownership
        // Here we detect if initiatedBy matches a pattern or flag for review
        if (event.getDescription() != null && event.getDescription().toLowerCase().contains("self")) {
            log.debug("Rule SELF_TRANSFER triggered for [{}]", event.getReferenceId());
            return new RuleResult(true, "SELF_TRANSFER", 20);
        }
        return RuleResult.notTriggered();
    }

    // ── Determine risk level from score ───────────────────────────────────────

    private RiskAssessment.RiskLevel determineRiskLevel(int score) {
        if (score >= 60) return RiskAssessment.RiskLevel.HIGH;
        if (score >= 30) return RiskAssessment.RiskLevel.MEDIUM;
        return RiskAssessment.RiskLevel.LOW;
    }

    // ── Publish fraud alert to Kafka ──────────────────────────────────────────
    private void publishFraudAlert(TransactionEvent event, int riskScore, RiskAssessment.RiskLevel riskLevel, List<String> triggeredRules) {
        FraudAlertEvent alert = FraudAlertEvent.builder()
                .referenceId(event.getReferenceId())
                .sourceAccountNumber(event.getSourceAccountNumber())
                .initiatedBy(event.getInitiatedBy())
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .riskLevel(FraudAlertEvent.RiskLevel.valueOf(riskLevel.name()))
                .riskScore(riskScore)
                .triggeredRules(triggeredRules)
                .detectedAt(LocalDateTime.now())
                .build();

        fraudAlertKafkaTemplate.send(fraudAlertTopic, event.getReferenceId(), alert);
        log.warn("🚨 FRAUD ALERT published for transaction [{}] — score={} level={}", event.getReferenceId(), riskScore, riskLevel);
    }

    // ── Internal record for rule results ──────────────────────────────────────
    private record RuleResult(boolean triggered, String ruleName, int score) {
        static RuleResult notTriggered() {
            return new RuleResult(false, null, 0);
        }
    }
}
