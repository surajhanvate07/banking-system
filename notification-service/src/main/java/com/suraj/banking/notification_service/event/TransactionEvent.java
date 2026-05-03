package com.suraj.banking.notification_service.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Must match the TransactionEvent published by transaction-service
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionEvent {

    private String referenceId;
    private String sourceAccountNumber;
    private String destinationAccountNumber;
    private BigDecimal amount;
    private String currency;
    private String type;            // TRANSFER, DEPOSIT, WITHDRAWAL
    private String status;          // COMPLETED, FAILED, REVERSED
    private String initiatedBy;     // username
    private String description;
    private String failureReason;
    private LocalDateTime occurredAt;
}