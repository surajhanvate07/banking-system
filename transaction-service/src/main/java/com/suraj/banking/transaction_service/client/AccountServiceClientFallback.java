package com.suraj.banking.transaction_service.client;

import com.suraj.banking.transaction_service.dto.AccountResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

// Invoked by Resilience4j when account-service is down or circuit is open
@Slf4j
@Component
public class AccountServiceClientFallback implements AccountServiceClient {
    @Override
    public AccountResponse getAccount(String accountNumber) {
        log.error("CIRCUIT BREAKER: account-service is DOWN — getAccount({}) fallback triggered", accountNumber);
        throw new RuntimeException("Account service is currently unavailable. Please try again later.");
    }

    @Override
    public AccountResponse debit(String accountNumber, BigDecimal amount) {
        log.error("CIRCUIT BREAKER: account-service is DOWN — debit({}, {}) fallback triggered", accountNumber, amount);
        throw new RuntimeException("Account service is currently unavailable. Cannot process debit.");
    }

    @Override
    public AccountResponse credit(String accountNumber, BigDecimal amount) {
        log.error("CIRCUIT BREAKER: account-service is DOWN — credit({}, {}) fallback triggered", accountNumber, amount);
        throw new RuntimeException("Account service is currently unavailable. Cannot process credit.");
    }
}
