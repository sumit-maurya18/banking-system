package com.banking.bankingSystem.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record WithdrawalRequest(

        @NotNull(message = "Account ID is required")
        @Positive(message = "Account ID must be positive")
        Long accountId,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount

) {}