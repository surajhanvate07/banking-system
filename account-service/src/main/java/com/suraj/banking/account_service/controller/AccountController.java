package com.suraj.banking.account_service.controller;

import com.suraj.banking.account_service.dto.AccountResponse;
import com.suraj.banking.account_service.dto.CreateAccountRequest;
import com.suraj.banking.account_service.security.JwtUtil;
import com.suraj.banking.account_service.service.AccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;
    private final JwtUtil jwtUtil;

    // ── POST /api/accounts ────────────────────────────────────────────────────
    // Create a new bank account for the authenticated user
    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@RequestBody CreateAccountRequest createAccountRequest, @RequestHeader("X-Auth-Token") String token) {
        String username = extractAndValidateUsername(token);

        AccountResponse accountResponse = accountService.createAccount(createAccountRequest, username);

        return ResponseEntity.status(HttpStatus.CREATED).body(accountResponse);
    }

    // ── GET /api/accounts/my ──────────────────────────────────────────────────
    // Get all accounts belonging to the authenticated user
    // NOTE: /my must be declared BEFORE /{accountNumber} to avoid route conflict
    @GetMapping("/my")
    public ResponseEntity<List<AccountResponse>> getMyAccounts(@RequestHeader("X-Auth-Token") String token) {
        String username = extractAndValidateUsername(token);

        return ResponseEntity.ok(accountService.getMyAccounts(username));
    }

    // ── GET /api/accounts/{accountNumber} ─────────────────────────────────────
    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable String accountNumber) {
        return ResponseEntity.ok(accountService.getAccount(accountNumber));
    }

    // ── GET /api/accounts/{accountNumber}/balance ─────────────────────────────
    @GetMapping("/{accountNumber}/balance")
    public ResponseEntity<Map<String, Object>> getBalance(@PathVariable String accountNumber) {
        BigDecimal balance = accountService.getBalance(accountNumber);

        return ResponseEntity.ok(Map.of("accountNumber", accountNumber, "balance", balance));
    }

    // ── PUT /api/accounts/{accountNumber}/freeze ──────────────────────────────
    @PutMapping("/{accountNumber}/freeze")
    public ResponseEntity<AccountResponse> freezeAccount(@PathVariable String accountNumber, @RequestHeader("X-Auth-Token") String token) {
        jwtUtil.validateToken(token); // throws with specific reason
        // Only admins should freeze accounts — role check
        String role = jwtUtil.extractRole(token);

        if (!"ROLE_ADMIN".equals(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(accountService.freezeAccount(accountNumber));
    }

    // ── POST /api/accounts/{accountNumber}/credit ─────────────────────────────
    // Internal endpoint — called by Transaction Service via Feign (not exposed to end users)
    @PostMapping("/{accountNumber}/credit")
    public ResponseEntity<AccountResponse> credit(@PathVariable String accountNumber, @RequestParam BigDecimal amount) {
        return ResponseEntity.ok(accountService.credit(accountNumber, amount));
    }

    // ── POST /api/accounts/{accountNumber}/debit ──────────────────────────────
    // Internal endpoint — called by Transaction Service via Feign (not exposed to end users)
    @PostMapping("/{accountNumber}/debit")
    public ResponseEntity<AccountResponse> debit(@PathVariable String accountNumber, @RequestParam BigDecimal amount) {
        return ResponseEntity.ok(accountService.debit(accountNumber, amount));
    }

    // ── GET /api/accounts/test ────────────────────────────────────────────────
    // Sanity check endpoint
    @GetMapping("/test")
    public ResponseEntity<Map<String, String>> test(@RequestHeader(value = "X-Auth-Token", required = false) String token) {
        String username = token != null ? jwtUtil.extractUsername(token) : "anonymous";
        return ResponseEntity.ok(Map.of("status", "Account Service is UP", "authenticatedAs", username));
    }

    // ── private helper
    private String extractAndValidateUsername(String token) {
        if (token == null || token.isBlank()) {
            throw new SecurityException("Token is missing or empty");
        }
        jwtUtil.validateToken(token); // throws with specific reason
        return jwtUtil.extractUsername(token);
    }
}
