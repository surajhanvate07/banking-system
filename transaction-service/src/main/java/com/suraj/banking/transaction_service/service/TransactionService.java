package com.suraj.banking.transaction_service.service;

import com.suraj.banking.transaction_service.client.AccountServiceClient;
import com.suraj.banking.transaction_service.dto.AccountResponse;
import com.suraj.banking.transaction_service.dto.TransactionResponse;
import com.suraj.banking.transaction_service.dto.TransferRequest;
import com.suraj.banking.transaction_service.exception.DuplicateTransactionException;
import com.suraj.banking.transaction_service.exception.ResourceNotFoundException;
import com.suraj.banking.transaction_service.kafka.TransactionEventPublisher;
import com.suraj.banking.transaction_service.model.Transaction;
import com.suraj.banking.transaction_service.repository.TransactionRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountServiceClient accountServiceClient;
    private final TransactionEventPublisher eventPublisher;

    // ── Transfer ──────────────────────────────────────────────────────────────
    @Transactional
    public TransactionResponse transfer(TransferRequest request, String initiatedBy) {
        // 1. Idempotency check — reject duplicate referenceIds
        String referenceId = request.getReferenceId() != null ? request.getReferenceId() : UUID.randomUUID().toString();

        if (transactionRepository.existsByReferenceId(referenceId)) {
            log.warn("Duplicate transaction attempt for referenceId: {}", referenceId);
            throw new DuplicateTransactionException("Transaction with referenceId " + referenceId + " already exists.");
        }

        // 2. Validate request
        if (request.getSourceAccountNumber().equals(request.getDestinationAccountNumber())) {
            throw new IllegalArgumentException("Source and destination accounts cannot be the same.");
        }

        // 3. Verify source account exists and belongs to the initiating user (via Feign)
        AccountResponse sourceAccount = getAccountWithCircuitBreaker(request.getSourceAccountNumber());
        if (sourceAccount != null && !sourceAccount.getOwnerUsername().equals(initiatedBy)) {
            throw new SecurityException("You do not own the source account: " + request.getSourceAccountNumber());
        }

        // 4. Verify destination account exists (via Feign)
        getAccountWithCircuitBreaker(request.getDestinationAccountNumber());

        // 5. Save transaction as PENDING
        Transaction transaction = Transaction.builder()
                .referenceId(referenceId)
                .sourceAccountNumber(request.getSourceAccountNumber())
                .destinationAccountNumber(request.getDestinationAccountNumber())
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "INR")
                .type(Transaction.TransactionType.TRANSFER)
                .status(Transaction.TransactionStatus.PENDING)
                .description(request.getDescription())
                .initiatedBy(initiatedBy)
                .build();

        transactionRepository.save(transaction);
        log.info("Transaction [{}] saved as PENDING", referenceId);

        // 6. Debit source account (via Feign)
        try {
            debitWithCircuitBreaker(request.getSourceAccountNumber(), request.getAmount());
            log.info("Debited {} from {}", request.getAmount(), request.getSourceAccountNumber());
        } catch (Exception e) {
            // Debit failed — mark transaction as FAILED, no need to compensate
            return failTransaction(transaction, "Debit failed: " + e.getMessage());
        }

        // 7. Credit destination account (via Feign)
        try {
            creditWithCircuitBreaker(request.getDestinationAccountNumber(), request.getAmount());
            log.info("Credited {} to {}", request.getAmount(), request.getDestinationAccountNumber());
        } catch (Exception e) {
            // Credit failed AFTER debit succeeded — must compensate (reverse the debit)
            log.error("Credit failed for [{}]. Initiating compensating transaction (reversal).", referenceId);
            initiateCompensation(transaction, e.getMessage());
            return failTransaction(transaction, "Credit failed, debit reversed: " + e.getMessage());
        }

        // 8. Mark transaction as COMPLETED
        transaction.setStatus(Transaction.TransactionStatus.COMPLETED);
        transaction.setCompletedAt(LocalDateTime.now());
        Transaction savedTransaction = transactionRepository.save(transaction);
        log.info("Transaction [{}] COMPLETED", referenceId);

        // 9. Publish Kafka event — Notification & Fraud Detection services will consume this
        eventPublisher.publishTransactionCompleted(savedTransaction);

        return TransactionResponse.from(savedTransaction);
    }

    // ── Get Transaction by Reference ──────────────────────────────────────────
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(String referenceId) {
        return transactionRepository.findByReferenceId(referenceId).map(TransactionResponse::from).orElseThrow(() -> new ResourceNotFoundException("Transaction not found for: " + referenceId));
    }

    // ── Get All Transactions for an Account ───────────────────────────────────
    @Transactional(readOnly = true)
    public List<TransactionResponse> getAccountTransactions(String accountNumber) {
        List<Transaction> transactionList = transactionRepository.findBySourceAccountNumberOrDestinationAccountNumber(accountNumber, accountNumber);

        return transactionList.stream().map(TransactionResponse::from).toList();
    }

    // ── Get All Transactions initiated by user ────────────────────────────────
    @Transactional(readOnly = true)
    public List<TransactionResponse> getMyTransactions(String username) {
        return transactionRepository.findByInitiatedBy(username).stream().map(TransactionResponse::from).toList();
    }

    // ── Circuit-broken Feign calls ─────────────────────────────────────────
    // "account-service" matches the instance name in application.yml
//    @CircuitBreaker(name = "account-service", fallbackMethod = "getAccountFallback")
    public AccountResponse getAccountWithCircuitBreaker(String accountNumber) {
        return accountServiceClient.getAccount(accountNumber);
    }

//    @CircuitBreaker(name = "account-service", fallbackMethod = "debitFallback")
    public AccountResponse debitWithCircuitBreaker(String accountNumber, BigDecimal amount) {
        return accountServiceClient.debit(accountNumber, amount);
    }

//    @CircuitBreaker(name = "account-service", fallbackMethod = "creditFallback")
    public AccountResponse creditWithCircuitBreaker(String accountNumber, BigDecimal amount) {
        return accountServiceClient.credit(accountNumber, amount);
    }

    // ── Fallback methods — signature must match + add Throwable param ──────
    private AccountResponse getAccountFallback(String accountNumber, Throwable t) {
        log.error("CIRCUIT BREAKER [getAccount]: account-service unavailable for account {}. Reason: {}",
                accountNumber, t.getMessage());
        throw new RuntimeException("Account service is currently unavailable. Please try again later.");
    }

    private AccountResponse debitFallback(String accountNumber, BigDecimal amount, Throwable t) {
        log.error("CIRCUIT BREAKER [debit]: account-service unavailable. account={}, amount={}. Reason: {}",
                accountNumber, amount, t.getMessage());
        throw new RuntimeException("Cannot process debit — account service unavailable.");
    }

    private AccountResponse creditFallback(String accountNumber, BigDecimal amount, Throwable t) {
        log.error("CIRCUIT BREAKER [credit]: account-service unavailable. account={}, amount={}. Reason: {}",
                accountNumber, amount, t.getMessage());
        throw new RuntimeException("Cannot process credit — account service unavailable.");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private TransactionResponse failTransaction(Transaction transaction, String reason) {
        transaction.setStatus(Transaction.TransactionStatus.FAILED);
        transaction.setFailureReason(reason);
        transaction.setCompletedAt(LocalDateTime.now());
        Transaction saved = transactionRepository.save(transaction);
        eventPublisher.publishTransactionFailed(saved);
        log.error("Transaction [{}] FAILED: {}", transaction.getReferenceId(), reason);
        return TransactionResponse.from(saved);
    }

    private void initiateCompensation(Transaction transaction, String creditFailureReason) {
        // Reverse the debit by crediting back to the source account
        try {
            accountServiceClient.credit(transaction.getSourceAccountNumber(), transaction.getAmount());

            // Record the reversal as a separate REVERSED transaction for audit trail
            Transaction reversal = Transaction.builder()
                    .referenceId("REVERSAL-" + transaction.getReferenceId())
                    .sourceAccountNumber(transaction.getDestinationAccountNumber())
                    .destinationAccountNumber(transaction.getSourceAccountNumber())
                    .amount(transaction.getAmount())
                    .currency(transaction.getCurrency())
                    .type(Transaction.TransactionType.TRANSFER)
                    .status(Transaction.TransactionStatus.REVERSED)
                    .description("Compensating reversal for failed transaction: " + transaction.getReferenceId())
                    .initiatedBy("SYSTEM")
                    .completedAt(LocalDateTime.now())
                    .build();

            transactionRepository.save(reversal);
            log.info("Compensating transaction saved for [{}]", transaction.getReferenceId());
        } catch (Exception e) {
            // Compensation itself failed — this is a critical inconsistency that needs manual intervention
            log.error("CRITICAL: Compensation failed for transaction [{}]. Manual intervention required! Error: {}", transaction.getReferenceId(), e.getMessage());
        }
    }
}