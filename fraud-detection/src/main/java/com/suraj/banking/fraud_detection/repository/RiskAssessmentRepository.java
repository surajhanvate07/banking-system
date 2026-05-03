package com.suraj.banking.fraud_detection.repository;

import com.suraj.banking.fraud_detection.model.RiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {

    Optional<RiskAssessment> findByReferenceId(String referenceId);

    // Count transactions from a user within a time window — used for velocity check
    @Query("SELECT COUNT(r) FROM RiskAssessment r WHERE r.initiatedBy = :username AND r.assessedAt >= :since")
    long countRecentTransactionsByUser(String username, LocalDateTime since);

    // Count transactions from an account within a time window
    @Query("SELECT COUNT(r) FROM RiskAssessment r WHERE r.sourceAccountNumber = :accountNumber AND r.assessedAt >= :since")
    long countRecentTransactionsByAccount(String accountNumber, LocalDateTime since);

    List<RiskAssessment> findByInitiatedByAndRiskLevelIn(String username, List<RiskAssessment.RiskLevel> levels);
}