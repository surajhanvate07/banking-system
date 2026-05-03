package com.suraj.banking.account_service.dto;

import com.suraj.banking.account_service.model.Account;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CreateAccountRequest {

    private Account.AccountType accountType;    // SAVINGS or CURRENT

    // Initial deposit — defaults to 0 if not provided
    @Builder.Default
    private BigDecimal initialDeposit = BigDecimal.ZERO;

    // Currency code e.g. INR, USD
    @Builder.Default
    private String currency = "INR";
}
