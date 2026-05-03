package com.suraj.banking.transaction_service.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Unique reference for idempotency — client sends this to prevent duplicate transactions
    @Column(nullable = false, unique = true)
    private String referenceId;

    @Column(nullable = false)
    private String sourceAccountNumber;

    @Column(nullable = false)
    private String destinationAccountNumber;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    // Human-readable reason — e.g. "Rent payment", "Salary"
    private String description;

    // Populated when status = FAILED
    private String failureReason;

    // Username of the initiator (extracted from JWT)
    @Column(nullable = false)
    private String initiatedBy;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime completedAt;

    // ── Enums ─────────────────────────────────────────────────────────────────

    public enum TransactionType {
        TRANSFER,       // between two accounts
        DEPOSIT,        // external money in
        WITHDRAWAL      // external money out
    }

    public enum TransactionStatus {
        PENDING,
        COMPLETED,
        FAILED,
        REVERSED        // compensating transaction applied
    }
}
