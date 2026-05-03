package com.suraj.banking.transaction_service.client;

import com.suraj.banking.transaction_service.dto.AccountResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

// name = Eureka service name of account-service
// fallback = what to do when account-service is down (Circuit Breaker)
@FeignClient(name = "account-service", path = "/api/accounts", fallback = AccountServiceClientFallback.class)
public interface AccountServiceClient {

    @GetMapping("/{accountNumber}")
    AccountResponse getAccount(@PathVariable String accountNumber);

    @PostMapping("/{accountNumber}/debit")
    AccountResponse debit(@PathVariable String accountNumber, @RequestParam BigDecimal amount);

    @PostMapping("/{accountNumber}/credit")
    AccountResponse credit(@PathVariable String accountNumber, @RequestParam BigDecimal amount);
}
