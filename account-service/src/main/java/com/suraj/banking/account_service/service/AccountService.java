package com.suraj.banking.account_service.service;

import com.suraj.banking.account_service.dto.AccountResponse;
import com.suraj.banking.account_service.dto.CreateAccountRequest;
import com.suraj.banking.account_service.exception.AccountNotFoundException;
import com.suraj.banking.account_service.exception.InsufficientBalanceException;
import com.suraj.banking.account_service.model.Account;
import com.suraj.banking.account_service.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;

    // ── Create Account ────────────────────────────────────────────────────────
    @Transactional
    public AccountResponse createAccount(CreateAccountRequest createAccountRequest, String ownerUsername) {
        log.info("Creating account for user: {}", ownerUsername);
        String accountNumber = generateUniqueAccountNumber();
        log.info("Generated account number: {} for user: {}", accountNumber, ownerUsername);

        Account account = Account.builder()
                .accountNumber(accountNumber)
                .ownerUsername(ownerUsername)
                .accountType(createAccountRequest.getAccountType())
                .balance(createAccountRequest.getInitialDeposit())
                .currency(createAccountRequest.getCurrency())
                .status(Account.AccountStatus.ACTIVE)
                .build();

        Account savedAccount = accountRepository.save(account);

        log.info("Created account {} for user {}", accountNumber, ownerUsername);
        return AccountResponse.from(account);
    }

    // ── Get Account by Number ─────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountNumber) {
        Account account = findByAccountNumber(accountNumber);
        return AccountResponse.from(account);
    }

    // ── Get All Accounts for User ─────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<AccountResponse> getMyAccounts(String ownerUsername) {
        return accountRepository.findByOwnerUsername(ownerUsername).stream().map(AccountResponse::from).toList();
    }

    // ── Get Balance ───────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public BigDecimal getBalance(String accountNumber) {
        return findByAccountNumber(accountNumber).getBalance();
    }

    // ── Freeze Account ────────────────────────────────────────────────────────
    @Transactional
    public AccountResponse freezeAccount(String accountNumber) {
        Account account = findByAccountNumber(accountNumber);
        account.setStatus(Account.AccountStatus.FROZEN);

        Account frozenAccount = accountRepository.save(account);
        return AccountResponse.from(frozenAccount);
    }

    // ── Credit (called internally by Transaction Service via Feign) ───────────
    @Transactional
    public AccountResponse credit(String accountNumber, BigDecimal amount) {
        validateAmount(amount);

        Account account = findActiveAccount(accountNumber);
        account.setBalance(account.getBalance().add(amount));

        log.info("Credited {} to account {}", amount, accountNumber);
        return AccountResponse.from(accountRepository.save(account));
    }

    // ── Debit (called internally by Transaction Service via Feign) ────────────
    @Transactional
    public AccountResponse debit(String accountNumber, BigDecimal amount) {
        validateAmount(amount);

        Account account = findActiveAccount(accountNumber);

        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(accountNumber, account.getBalance(), amount);
        }

        account.setBalance(account.getBalance().subtract(amount));

        log.info("Debited {} from account {}", amount, accountNumber);
        return AccountResponse.from(accountRepository.save(account));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Account findByAccountNumber(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber).orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    private Account findActiveAccount(String accountNumber) {
        Account account = findByAccountNumber(accountNumber);
        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Account " + accountNumber + " is not active. Status: " + account.getStatus());
        }
        return account;
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    private String generateUniqueAccountNumber() {
        String accountNumber;
        do {
            accountNumber = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000_000L, 10_000_000_000_000L)); // 12-digit range
        } while (accountRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }
}
