package com.banking.bankingSystem.dto.response;

import com.banking.bankingSystem.enums.AccountType;

import java.math.BigDecimal;

public record CreatedCustomerResponse(
        Long userId,
        Long customerId,
        Long accountId,
        String fullName,
        String email,
        String phoneNumber,
        String accountNumber,
        AccountType accountType,
        BigDecimal balance,
        String status
) {}