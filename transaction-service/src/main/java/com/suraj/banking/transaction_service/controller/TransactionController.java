package com.suraj.banking.transaction_service.controller;

import com.suraj.banking.transaction_service.dto.TransactionResponse;
import com.suraj.banking.transaction_service.dto.TransferRequest;
import com.suraj.banking.transaction_service.security.JwtUtil;
import com.suraj.banking.transaction_service.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;
    private final JwtUtil jwtUtil;

    // ── POST /api/transactions/transfer ───────────────────────────────────────
    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@RequestBody TransferRequest request, @RequestHeader("X-Auth-Token") String token) {
        String username = extractAndValidate(token);

        TransactionResponse transactionResponse = transactionService.transfer(request, username);

        // Return 201 if completed, 202 if still processing/failed (async awareness)
        HttpStatus status = switch (transactionResponse.getStatus()) {
            case COMPLETED -> HttpStatus.CREATED;
            case FAILED -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.ACCEPTED;
        };

        return ResponseEntity.status(status).body(transactionResponse);
    }

    // ── GET /api/transactions/{referenceId} ───────────────────────────────────
    @GetMapping("/{referenceId}")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable String referenceId, @RequestHeader("X-Auth-Token") String token) {
        extractAndValidate(token);
        return ResponseEntity.ok(transactionService.getTransaction(referenceId));
    }

    // ── GET /api/transactions/my ───────────────────────────────────────────────
    @GetMapping("/my")
    public ResponseEntity<List<TransactionResponse>> getMyTransactions(@RequestHeader("X-Auth-Token") String token) {
        String username = extractAndValidate(token);
        return ResponseEntity.ok(transactionService.getMyTransactions(username));
    }

    // ── GET /api/transactions/account/{accountNumber} ─────────────────────────
    @GetMapping("/account/{accountNumber}")
    public ResponseEntity<List<TransactionResponse>> getAccountTransactions(@PathVariable String accountNumber, @RequestHeader("X-Auth-Token") String token) {
        extractAndValidate(token);
        return ResponseEntity.ok(transactionService.getAccountTransactions(accountNumber));
    }

    // ── GET /api/transactions/test ────────────────────────────────────────────
    @GetMapping("/test")
    public ResponseEntity<Map<String, String>> test(@RequestHeader(value = "X-Auth-Token", required = false) String token) {
        String username = token != null ? jwtUtil.extractUsername(token) : "anonymous";
        return ResponseEntity.ok(Map.of("status", "Transaction Service is UP", "authenticatedAs", username));
    }

    // ── Helper ────────────────────────────────────────────────────────────────
    private String extractAndValidate(String token) {
        if (token == null || token.isBlank()) {
            throw new SecurityException("Token is missing or empty");
        }
        jwtUtil.validateTokenOrThrow(token);
        return jwtUtil.extractUsername(token);
    }
}
