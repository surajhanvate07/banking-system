package com.suraj.banking.transaction_service.event;

import com.suraj.banking.transaction_service.model.Transaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
    private Transaction.TransactionType type;
    private Transaction.TransactionStatus status;
    private String initiatedBy;
    private String description;
    private String failureReason;       // populated only on FAILED events
    private LocalDateTime occurredAt;

    public static TransactionEvent from(Transaction transaction) {
        return TransactionEvent.builder()
                .referenceId(transaction.getReferenceId())
                .sourceAccountNumber(transaction.getSourceAccountNumber())
                .destinationAccountNumber(transaction.getDestinationAccountNumber())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .type(transaction.getType())
                .status(transaction.getStatus())
                .initiatedBy(transaction.getInitiatedBy())
                .description(transaction.getDescription())
                .failureReason(transaction.getFailureReason())
                .occurredAt(LocalDateTime.now())
                .build();
    }
}